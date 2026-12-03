package edu.sswu.jjanchall.ui.setting

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth

class BasicReportTest {

    private val nov = YearMonth.of(2026, 11)

    @Test
    fun `가장 많이 쓴 카테고리와 비율을 요약에 넣는다`() {
        val r = BasicReport.build(nov, mapOf("식비" to 62_000L, "교통" to 38_000L), 0, 0)
        assertTrue(r.summary, r.summary.contains("2026년 11월"))
        assertTrue(r.summary, r.summary.contains("총 100,000원"))
        assertTrue(r.summary, r.summary.contains("식비 지출이 62%"))
    }

    @Test
    fun `팁은 항상 서로 다른 3개`() {
        val cases = listOf(
            mapOf("식비" to 12_500L),
            mapOf("기타" to 3_000L),
            mapOf("식비" to 50_000L, "교통" to 20_000L, "쇼핑" to 10_000L, "생활" to 5_000L),
            mapOf("카페" to 30_000L),
        )
        for (totals in cases) {
            val tips = BasicReport.build(nov, totals, 0, 0).tips
            assertEquals(totals.toString(), 3, tips.size)
            assertEquals(totals.toString(), 3, tips.toSet().size)
        }
    }

    @Test
    fun `예산을 넘으면 초과 금액과 예산 팁을 보여준다`() {
        val r = BasicReport.build(nov, mapOf("식비" to 350_000L), 0, 300_000)
        assertTrue(r.summary, r.summary.contains("50,000원 더 썼어요"))
        assertTrue(r.tips.toString(), r.tips.any { it.contains("주 단위") })
    }

    @Test
    fun `예산이 없으면 지난달과 비교한다`() {
        val up = BasicReport.build(nov, mapOf("식비" to 120_000L), 100_000, 0)
        assertTrue(up.summary, up.summary.contains("지난달보다 20% 늘었어요"))
        val down = BasicReport.build(nov, mapOf("식비" to 80_000L), 100_000, 0)
        assertTrue(down.summary, down.summary.contains("지난달보다 20% 줄었어요"))
    }

    @Test
    fun `식비 팁은 20퍼센트 절약 금액을 천원 단위로 알려준다`() {
        val r = BasicReport.build(nov, mapOf("식비" to 12_500L), 0, 0)
        assertTrue(r.tips.first(), r.tips.first().contains("2,000원"))
    }
}
