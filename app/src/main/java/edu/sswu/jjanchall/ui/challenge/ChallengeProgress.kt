package edu.sswu.jjanchall.ui.challenge

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 챌린지 진행 상태 계산을 한 곳에 모아 둔 규칙
 *
 * - 무지출 성공은 하루가 끝나야 인정 → 오늘은 세지 않고 어제까지만 계산
 * - 종료일 다음 날부터 끝난 챌린지 (종료일 당일은 D-Day로 진행 중)
 * - 끝난 챌린지는 성공 일수가 목표 일수 이상이면 성공
 */
object ChallengeProgress {

    /** "yyyy-MM-dd" 문자열을 날짜로 변환 (형식이 틀리면 null) */
    fun parseDate(text: String?): LocalDate? =
        text?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    /** 무지출 성공 일수: 시작일부터 (종료일과 어제 중 더 이른 날)까지 지출 없는 날 수 */
    fun completedDays(
        start: LocalDate,
        end: LocalDate,
        spentDates: Set<LocalDate>,
        today: LocalDate = LocalDate.now()
    ): Int {
        val lastDate = minOf(end, today.minusDays(1))
        if (lastDate.isBefore(start)) return 0

        val totalDays = ChronoUnit.DAYS.between(start, lastDate) + 1
        val spentCount = spentDates.count { date ->
            !date.isBefore(start) && !date.isAfter(lastDate)
        }

        return (totalDays - spentCount).toInt().coerceAtLeast(0)
    }

    /** 종료일이 지났는지 (종료일 다음 날부터 true) */
    fun isFinished(
        endDate: String?,
        today: LocalDate = LocalDate.now()
    ): Boolean {
        val end = parseDate(endDate) ?: return false
        return today.isAfter(end)
    }

    /** 목표 달성 여부 */
    fun isSuccess(completedDays: Int, targetDays: Int): Boolean =
        targetDays > 0 && completedDays >= targetDays
}
