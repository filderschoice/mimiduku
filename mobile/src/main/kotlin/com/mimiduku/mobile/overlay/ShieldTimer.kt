package com.mimiduku.mobile.overlay

import com.mimiduku.mobile.detect.AdScreenState
import com.mimiduku.mobile.mode.UsageMode

/**
 * 広告画面のタップシールドを張るかを決める。
 *
 * 張るのは、こどもモードで全画面の広告（広告 SDK の Activity と判定できたもの）のときだけ。アプリ内のバナー広告は
 * ノードの位置で覆う必要があり、領域を誤ると子供が操作できなくなるおそれがあるため張らない（2026-11-23 の実機調査で見送りと決めた。BL-025）。
 * 判定の誤りで子供が操作できなくならないよう、同じ広告画面で張り続けるのは [maxMillis] までにする。
 * 時間切れの後は、その広告画面が終わるまで張り直さない。
 * 残り秒数が読めていた広告で、秒数の表示が消えたとき（カウントダウンが終わり、広告の閉じるボタンが押せる状態）も外し、
 * その広告画面が終わるまで張り直さない。閉じるボタンまでシールドが塞いで、子供が60秒近く操作できなくなるのを防ぐ。
 * 「広告画面が終わった」とみなすのは、広告画面でない状態が [graceMillis] 以上続いたときだけ。別ウィンドウやキーボードの切り替えで
 * 判定が一瞬外れても、外した直後に同じ広告へ張り直さない。
 */
class ShieldTimer(
    private val maxMillis: Long = MAX_SHIELD_MILLIS,
    private val graceMillis: Long = GRACE_MILLIS,
) {
    private var idleSince: Long? = null
    private var since: Long? = null
    private var sawCountdown = false
    private var released = false

    /** 利用者が「さわれるようにする」を押したとき。その広告画面が終わるまで張り直さない。 */
    fun release() {
        released = true
    }

    fun shouldShield(
        state: AdScreenState?,
        nowMillis: Long,
    ): Boolean {
        val wanted = state != null && state.fullScreen && state.mode == UsageMode.CHILD
        trackGap(wanted, nowMillis)
        if (wanted && !released) update(state, nowMillis)
        return wanted && !released
    }

    /** 広告画面でない状態の長さを測り、猶予以上続いたら（その途中でも、広告画面へ戻った時点でも）状態を戻す。 */
    private fun trackGap(
        wanted: Boolean,
        nowMillis: Long,
    ) {
        val idle = idleSince ?: nowMillis
        idleSince = if (wanted) null else idle
        if (nowMillis - idle >= graceMillis) reset()
    }

    private fun update(
        state: AdScreenState?,
        nowMillis: Long,
    ) {
        val start = since ?: nowMillis.also { since = it }
        if (state?.countdownSeconds != null) sawCountdown = true
        val countdownEnded = sawCountdown && state?.countdownSeconds == null
        released = countdownEnded || nowMillis - start >= maxMillis
    }

    private fun reset() {
        since = null
        sawCountdown = false
        released = false
    }

    companion object {
        const val MAX_SHIELD_MILLIS = 60_000L

        /** 広告画面でない状態がこの時間続いたら、広告画面が終わったとみなして状態を戻す。 */
        const val GRACE_MILLIS = 3_000L
    }
}
