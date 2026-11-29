package com.mimiduku.mobile.overlay

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView
import com.mimiduku.mobile.R

/**
 * 警告バナーを `TYPE_ACCESSIBILITY_OVERLAY` で画面上部に出す。
 *
 * バナーは `FLAG_NOT_TOUCH_MODAL` で自分の領域のタッチだけを受け取り、バナーの外のタッチは下のアプリへ届く
 * （タップを吸収するシールドは MVP の範囲外）。同時に出すバナーは1つで、新しいものが来たら置き換える。
 * AccessibilityService のコンテキストから使うこと（他のコンテキストではこの種類のウィンドウを追加できない）。
 */
class OverlayController(
    private val context: Context,
    /** バッジの置き場所を保存する。ドラッグや最小化のたびに呼ばれる。 */
    private val onBadgePlacementChanged: (BadgePlacement) -> Unit,
    private val onGoBack: () -> Unit,
    /** バッジの「×」が押されたとき。バッジを隠す設定へ切り替える。 */
    private val onBadgeClose: () -> Unit = {},
    /** 案内パネルの「もどる」。本物の閉じるボタンの代理タップを試し、だめなら戻る（BL-021）。 */
    private val onAdClose: () -> Unit = onGoBack,
    /** 案内パネルの「さわれるようにする」。シールドを外し、同じ広告画面では張り直さない。 */
    private val onShieldRelease: () -> Unit = {},
) {
    private val windowManager = context.getSystemService(WindowManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val dismissRunnable = Runnable { dismiss() }
    private var current: View? = null
    private var adPanel: View? = null
    private var adPanelSpec: AdPanelSpec? = null
    private var shield: View? = null
    private val badge = BadgeOverlay(context, windowManager, onBadgePlacementChanged, onBadgeClose)
    private val shieldTimeoutRunnable = Runnable { setShield(false) }
    private var releaseOffered = false
    private val offerReleaseRunnable =
        Runnable {
            releaseOffered = true
            adPanel?.findViewById<Button>(R.id.ad_panel_release)?.visibility = View.VISIBLE
        }

    /** [onExclude] があれば「今後は確認しない」のボタンを出す。押すとバナーを閉じて呼ぶ。 */
    fun show(
        spec: BannerSpec,
        onExclude: (() -> Unit)? = null,
    ) {
        dismiss()
        val view = LayoutInflater.from(context).inflate(R.layout.overlay_banner, null)
        val arg = spec.formatArgRes?.let(context::getString)
        view.findViewById<TextView>(R.id.banner_title).text = context.format(spec.titleRes, arg)
        view.findViewById<TextView>(R.id.banner_message).text = context.format(spec.messageRes, arg)
        view.findViewById<Button>(R.id.banner_primary).apply {
            setText(spec.primaryLabelRes)
            setOnClickListener {
                dismiss()
                if (spec.primaryAction == BannerAction.GO_BACK) onGoBack()
            }
        }
        spec.secondaryLabelRes?.let { label ->
            view.findViewById<Button>(R.id.banner_secondary).apply {
                visibility = View.VISIBLE
                setText(label)
                setOnClickListener { dismiss() }
            }
        }
        if (onExclude != null && spec.secondaryLabelRes != null) {
            view.findViewById<Button>(R.id.banner_exclude).apply {
                visibility = View.VISIBLE
                setOnClickListener {
                    dismiss()
                    onExclude()
                }
            }
        }
        // 追加に失敗したら（権限の取り消しなど）、状態を残さずバナーを諦める。
        if (!windowManager.tryAddView(view, OverlayLayout.edge(Gravity.TOP))) return
        current = view
        handler.postDelayed(dismissRunnable, spec.autoDismissMillis)
    }

    /**
     * 広告画面の案内パネルを画面下部に出す（[spec] が null なら消す）。内容が変わらなければ何もしない。
     * 警告バナーとは別のウィンドウで、広告画面にいる間は出し続ける。
     */
    fun showAdPanel(spec: AdPanelSpec?) {
        if (spec == adPanelSpec) return
        adPanelSpec = spec
        if (spec == null) {
            removeAdPanel()
            return
        }
        val view = adPanel ?: createAdPanel(spec)
        if (view == null) {
            // 追加に失敗した。状態を残すと次の同じ内容で何もしなくなるため、元へ戻して次の機会に出し直せる。
            adPanelSpec = null
        } else {
            view.findViewById<TextView>(R.id.ad_panel_message).text =
                spec.countdownSeconds?.let { context.getString(spec.countdownMessageRes, it) }
                    ?: context.getString(spec.messageRes)
            view.findViewById<Button>(R.id.ad_panel_back).setText(spec.backLabelRes)
        }
    }

    private fun createAdPanel(spec: AdPanelSpec): View? {
        val panel = LayoutInflater.from(context).inflate(R.layout.overlay_ad_panel, null)
        panel.findViewById<Button>(R.id.ad_panel_back).setOnClickListener { onAdClose() }
        panel.findViewById<Button>(R.id.ad_panel_release).apply {
            setText(spec.releaseLabelRes)
            visibility = if (releaseOffered) View.VISIBLE else View.GONE
            setOnClickListener {
                onShieldRelease()
                setShield(false)
            }
        }
        return panel.takeIf { windowManager.tryAddView(it, OverlayLayout.edge(Gravity.BOTTOM)) }?.also { adPanel = it }
    }

    /**
     * 全画面のタップシールドを張る・外す。シールドは半透明でタップを吸収し、案内パネル（大きな「もどる」）だけを押せる
     * ようにする。判定の誤りで操作できなくなるのを防ぐため、[ShieldTimer.MAX_SHIELD_MILLIS] で自動的に外す。
     */
    fun setShield(on: Boolean) {
        if (on == (shield != null)) return
        handler.removeCallbacks(shieldTimeoutRunnable)
        handler.removeCallbacks(offerReleaseRunnable)
        if (!on) {
            releaseOffered = false
            adPanel?.findViewById<Button>(R.id.ad_panel_release)?.visibility = View.GONE
            shield?.let { runCatching { windowManager.removeView(it) } }
            shield = null
            return
        }
        val view =
            View(context).apply {
                setBackgroundColor(SHIELD_COLOR)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                // タップを吸収するだけで、下の広告へは渡さない。
                setOnTouchListener { touched, _ -> touched.performClick() }
                setOnClickListener { }
            }
        // シールドの追加に失敗したら、張ったことにせずタイマーも張らない（「もどる」の無いシールドを残さない）。
        if (windowManager.tryAddView(view, OverlayLayout.shield())) {
            shield = view
            handler.postDelayed(shieldTimeoutRunnable, ShieldTimer.MAX_SHIELD_MILLIS)
            handler.postDelayed(offerReleaseRunnable, RELEASE_OFFER_MILLIS)
            raiseAdPanel()
        }
    }

    /** 案内パネルをシールドより上に置くため、出ていれば付け直す。失敗したら、「もどる」の無いシールドも外す。 */
    private fun raiseAdPanel() {
        val panel = adPanel ?: return
        runCatching { windowManager.removeView(panel) }
        if (!windowManager.tryAddView(panel, OverlayLayout.edge(Gravity.BOTTOM))) {
            adPanel = null
            adPanelSpec = null
            setShield(false)
        }
    }

    /**
     * みみづくバッジを出す（[expression] が null なら消す）。[placement] が置き場所で、バッジは指で動かせる。
     */
    fun setBadge(
        expression: BadgeExpression?,
        placement: BadgePlacement = BadgePlacement.DEFAULT,
    ) = badge.update(expression, placement)

    /** 画面の向きが変わったとき、バッジを同じ置き場所へ合わせ直す。 */
    fun relayoutBadge() = badge.relayout()

    /** 警告バナー・広告画面の案内パネル・シールド・バッジをすべて消す。 */
    fun dismissAll() {
        dismiss()
        adPanelSpec = null
        removeAdPanel()
        setShield(false)
        badge.remove()
    }

    private fun removeAdPanel() {
        adPanel?.let { view ->
            runCatching { windowManager.removeView(view) }
            adPanel = null
        }
    }

    fun dismiss() {
        handler.removeCallbacks(dismissRunnable)
        current?.let { view ->
            runCatching { windowManager.removeView(view) }
            current = null
        }
    }

    private companion object {
        /** 広告が透けて見える程度の半透明の黒。 */
        const val SHIELD_COLOR = 0x66000000

        /** シールドを張ってから「さわれるようにする」を出すまでの時間。 */
        const val RELEASE_OFFER_MILLIS = 5_000L
    }
}

/** ウィンドウの追加は、権限の取り消しなどで例外になりうる。失敗しても呼び出し元の処理を止めず、結果だけ返す。 */
private fun WindowManager.tryAddView(
    view: View,
    params: WindowManager.LayoutParams,
): Boolean = runCatching { addView(view, params) }.isSuccess

private fun Context.format(
    res: Int,
    arg: String?,
): String = if (arg == null) getString(res) else getString(res, arg)
