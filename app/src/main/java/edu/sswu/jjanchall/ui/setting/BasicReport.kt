package edu.sswu.jjanchall.ui.setting

import java.text.NumberFormat
import java.time.YearMonth
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * AI 호출이 안 될 때 보여주는 기본 소비 리포트
 * 지출 데이터만으로 요약 1개와 서로 다른 절약 팁 3개를 만들어요. (네트워크·비용 없음)
 */
object BasicReport {

    data class Result(val summary: String, val tips: List<String>)

    /**
     * @param totals 선택한 달의 카테고리별 지출 합계(원). 비어 있지 않아야 해요.
     * @param previousTotal 지난달 총 지출(원). 기록이 없으면 0
     * @param monthlyBudget 월 예산(원). 설정하지 않았으면 0
     */
    fun build(
        month: YearMonth,
        totals: Map<String, Long>,
        previousTotal: Long,
        monthlyBudget: Long,
    ): Result {
        require(totals.isNotEmpty())
        val total = totals.values.sum()
        val sorted = totals.entries.sortedByDescending { it.value }
        val top = sorted.first()
        val topPercent = percent(top.value, total)

        // 요약: 총액 + 가장 많이 쓴 카테고리 + (지난달 비교 또는 예산)
        val summary = buildString {
            append("${month.year}년 ${month.monthValue}월에는 총 ${won(total)}을 썼고, ")
            append("${top.key} 지출이 ${topPercent}%로 가장 많았어요.")
            when {
                monthlyBudget > 0 && total > monthlyBudget ->
                    append(" 월 예산보다 ${won(total - monthlyBudget)} 더 썼어요.")
                monthlyBudget > 0 ->
                    append(" 월 예산 안에서 ${won(monthlyBudget - total)}을 남겼어요.")
                previousTotal > 0 -> {
                    val diff = total - previousTotal
                    val rate = percent(abs(diff), previousTotal)
                    append(
                        if (diff >= 0) " 지난달보다 ${rate}% 늘었어요."
                        else " 지난달보다 ${rate}% 줄었어요."
                    )
                }
            }
        }

        // 팁: 많이 쓴 카테고리 순서대로 카테고리별 팁 → 모자라면 공통 팁으로 채우기
        val tips = mutableListOf<String>()
        for ((category, amount) in sorted) {
            val tip = categoryTip(category, amount) ?: continue
            if (tip !in tips) tips += tip
            if (tips.size == 2) break
        }
        if (monthlyBudget > 0 && total > monthlyBudget) {
            tips += "다음 달에는 예산 ${won(monthlyBudget)}을 주 단위로 나눠 한 주에 ${won(monthlyBudget / 4)} 안에서 써 보세요."
        }
        for (tip in COMMON_TIPS) {
            if (tips.size >= 3) break
            if (tip !in tips) tips += tip
        }
        return Result(summary, tips.take(3))
    }

    private fun categoryTip(category: String, amount: Long): String? {
        val save = won(roundDown(amount / 5)) // 20%만 줄여도 아낄 수 있는 돈
        return when (category) {
            "식비" -> "식비를 20%만 줄여도 ${save}을 아낄 수 있어요. 주 2번은 장을 봐서 직접 해 먹어 보세요."
            "교통" -> "가까운 거리는 걷거나 따릉이를 타고, 자주 타는 구간은 정기권이나 K-패스를 써 보세요."
            "쇼핑" -> "사고 싶은 물건은 장바구니에 넣고 하루 뒤에 다시 보세요. 쇼핑을 20%만 줄여도 ${save}이에요."
            "생활" -> "쓰지 않는 구독 서비스를 점검하고, 생필품은 룸메이트나 친구와 공동구매해 보세요."
            "기타" -> null
            else -> "$category 지출은 한 주 예산을 정해 두고 쓰면 ${save} 정도 아낄 수 있어요."
        }
    }

    private val COMMON_TIPS = listOf(
        "무지출 챌린지로 일주일에 이틀은 돈을 쓰지 않는 날을 만들어 보세요.",
        "카드 대신 한 주 생활비를 정해 두고 그 안에서만 써 보세요.",
        "영수증을 바로 기록하면 새는 돈을 빨리 찾을 수 있어요.",
    )

    private fun percent(part: Long, whole: Long): Int =
        if (whole == 0L) 0 else (100.0 * part / whole).roundToInt()

    /** 1,000원 단위로 내림 (1,000원 미만이면 그대로) */
    private fun roundDown(value: Long): Long = if (value >= 1000) value / 1000 * 1000 else value

    private fun won(value: Long): String =
        NumberFormat.getNumberInstance(Locale.KOREA).format(value) + "원"
}
