package com.cau.medicheck.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * 샘플 계정 데이터의 상태 공식 테스트. (DB_DESIGN 부록 D, 2026-11-17 결정 6: 시작일 32일 전)
 * 공식이 요일을 보므로 "오늘"을 2026-12-08(화)로 정해 두고 센다. 개수는 같은 공식을 python으로 돌려 센 값과 같다.
 */
class SampleDataTest {

    private val today = LocalDate.of(2026, 12, 8)

    private fun statusOf(offset: Int, medNo: Int, today: LocalDate = this.today): DoseStatus =
        SampleData.statusFor(offset, medNo, today.plusDays(offset.toLong()).dayOfWeek)

    /** 주어진 날짜 범위(오늘 기준 며칠 전)의 상태별 개수 */
    private fun countsOf(offsets: IntRange): Map<DoseStatus, Int> =
        offsets.flatMap { offset -> SampleData.MEDS.map { statusOf(offset, it.no) } }
            .groupingBy { it }.eachCount()

    /** 최근 4주(오늘 빼고 27일) 동안 그 약을 빠뜨린(건너뜀·미기록) 횟수 */
    private fun missesOf(medNo: Int, today: LocalDate = this.today): Int =
        (-27..-1).count { statusOf(it, medNo, today) != DoseStatus.TAKEN }

    @Test
    fun `기록은 32일 전부터 오늘까지 33일 약 5개라 165줄이다`() {
        assertEquals(-32, SampleData.START_OFFSET)
        assertEquals(33, SampleData.DAY_OFFSETS.count())
        assertEquals(165, SampleData.DAY_OFFSETS.count() * SampleData.MEDS.size)
    }

    @Test
    fun `어제까지 32일은 완료 138 건너뜀 12 미기록 10이다`() {
        val counts = countsOf(-32..-1)
        assertEquals(138, counts[DoseStatus.TAKEN])
        assertEquals(12, counts[DoseStatus.SKIPPED])
        assertEquals(10, counts[DoseStatus.PENDING])
    }

    @Test
    fun `오늘은 08시 약 3개만 복용 완료다`() {
        assertEquals(
            listOf(DoseStatus.TAKEN, DoseStatus.PENDING, DoseStatus.PENDING, DoseStatus.TAKEN, DoseStatus.TAKEN),
            SampleData.MEDS.map { statusOf(0, it.no) }
        )
    }

    @Test
    fun `최근 4일은 모두 복용 완료이고 5일 전에는 빠뜨린 약이 있다`() {
        assertTrue((-4..-1).all { offset -> SampleData.MEDS.all { statusOf(offset, it.no) == DoseStatus.TAKEN } })
        assertTrue(SampleData.MEDS.any { statusOf(-5, it.no) != DoseStatus.TAKEN })
    }

    @Test
    fun `빠뜨린 횟수는 약마다 다르고 어느 요일에 만들어도 마그네슘 오메가3 유산균 비타민 D 루테인 순이다`() {
        assertEquals(listOf(2, 4, 8, 1, 3), SampleData.MEDS.map { missesOf(it.no) })
        (0L..6L).forEach { shift ->
            val misses = SampleData.MEDS.map { missesOf(it.no, today.plusDays(shift)) }
            assertEquals(listOf(3, 2, 5, 1, 4), misses.indices.sortedByDescending { misses[it] }.map { it + 1 })
        }
    }

    @Test
    fun `마그네슘은 토요일마다 미기록이다`() {
        // 2026-11-28(토) = 10일 전, 2026-11-21(토) = 17일 전
        assertEquals(DoseStatus.PENDING, statusOf(-10, 3))
        assertEquals(DoseStatus.PENDING, statusOf(-17, 3))
        assertEquals(DoseStatus.TAKEN, statusOf(-10, 1))
    }

    @Test
    fun `샘플 약은 v3 fresh의 3개에 08시 약 2개를 더한 5개다`() {
        assertEquals(listOf("비타민 D", "오메가3", "마그네슘", "루테인", "유산균"), SampleData.MEDS.map { it.name })
        assertEquals(listOf("08:00", "12:30", "21:00", "08:00", "08:00"), SampleData.MEDS.map { it.time })
        assertEquals("MON,TUE,WED,THU,FRI,SAT,SUN", SampleData.REPEAT_DAYS)
    }

    @Test
    fun `영어 샘플 약은 이름과 복용량만 다르고 나머지는 같다`() {
        val english = SampleData.meds(korean = false)
        assertEquals(listOf("Vitamin D", "Omega-3", "Magnesium", "Lutein", "Probiotics"), english.map { it.name })
        assertEquals(listOf("1 tablet", "1 capsule", "1 tablet", "1 capsule", "2 capsules"), english.map { it.dosage })
        assertEquals(SampleData.MEDS.map { it.time to it.condition }, english.map { it.time to it.condition })
        assertEquals(SampleData.MEDS, SampleData.meds(korean = true))
        assertEquals("User", SampleData.displayName(korean = false))
    }

    @Test
    fun `먹은 시각은 예정보다 10분 일찍부터 76분 늦게 사이이고 오늘 기록에는 없다`() {
        val delays = (-32..-1).flatMap { offset -> SampleData.MEDS.map { SampleData.actedDelayMinutes(offset, it.no)!! } }
        assertTrue(delays.all { it in -10..76 })
        assertTrue(delays.any { it <= 30 } && delays.any { it > 30 })
        assertNull(SampleData.actedDelayMinutes(0, 1))
    }
}
