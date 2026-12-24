package com.deelabs.untisplus.cache

import com.deelabs.untisplus.api.client.ClassRegApi
import com.deelabs.untisplus.api.client.PublicClassRegApi
import com.deelabs.untisplus.api.client.StudentAbsenceAdminApi
import com.deelabs.untisplus.api.model.response.GetClassregDataResult
import com.deelabs.untisplus.api.model.response.PeriodDataResult
import com.deelabs.untisplus.api.model.untis.absence.StudentAbsence
import com.deelabs.untisplus.api.model.untis.classreg.ClassRegEvent
import com.deelabs.untisplus.api.model.untis.enumeration.ElementType
import com.deelabs.untisplus.api.model.untis.saa.SaaAbsenceDto
import com.deelabs.untisplus.api.model.untis.saa.SaaDataRequestDto
import com.deelabs.untisplus.api.model.untis.saa.SaaDataResponseDto
import com.deelabs.untisplus.api.model.untis.saa.SaaMetaDataDto
import com.deelabs.untisplus.api.model.untis.saa.SaaStudentDto
import com.deelabs.untisplus.api.model.untis.timetable.Period
import com.deelabs.untisplus.api.model.untis.timetable.PeriodData
import com.deelabs.untisplus.api.model.untis.timetable.PeriodText
import com.deelabs.untisplus.data.database.entities.User
import com.deelabs.untisplus.data.repository.ClassRegisterRepository
import com.deelabs.untisplus.data.repository.DefaultMasterDataRepository
import com.deelabs.untisplus.data.repository.RestClassRegisterRepository
import com.deelabs.untisplus.data.repository.TimetableRepository
import com.deelabs.untisplus.data.repository.UserRepository
import com.deelabs.untisplus.modules.SaaApiFactory
import crocodile8.universal_cache.CachedSource
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDateTime
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.mockito.Mockito

private class ClassRegisterCacheSource<Key : Any, Value : Any>(
	val cache: RecordingCache<Key, Value>,
	val source: SourceHarness<Key, Value>,
)

private fun <Key : Any, Value : Any> classRegisterHarness(
	provider: MutableCurrentUserProvider,
	valueForUser: (Long) -> Value,
): ClassRegisterCacheSource<Key, Value> {
	val cache = RecordingCache<Key, Value>()
	return ClassRegisterCacheSource(cache, SourceHarness(cache, { provider.currentUser!!.id }, valueForUser))
}

private fun classRegisterPeriod(userId: Long) = Period(
	id = userId,
	lessonId = userId,
	startDateTime = LocalDateTime(2026, 1, 1, 10, 0),
	endDateTime = LocalDateTime(2026, 1, 1, 11, 0),
	foreColor = "",
	backColor = "",
	innerForeColor = "",
	innerBackColor = "",
	text = PeriodText(lesson = "lesson-$userId", substitution = "", info = ""),
	homeWorks = emptyList(),
)

private fun classRegisterAbsence(userId: Long) = StudentAbsence(
	id = userId,
	studentId = userId,
	klasseId = 1L,
	startDateTime = LocalDateTime(2026, 1, 1, 10, 0),
	endDateTime = LocalDateTime(2026, 1, 1, 11, 0),
	owner = false,
	excused = false,
	excuse = null,
	absenceReasonId = 1L,
	absenceReason = "",
	text = "absence-$userId",
)

private fun classRegisterEvent(userId: Long) = ClassRegEvent(
	id = userId,
	eventReasonId = 1L,
	elementId = userId,
	elementType = ElementType.CLASS,
	text = "event-$userId",
	dateTime = "10:00",
	write = false,
	delete = false,
)

private fun classRegisterPeriodData(userId: Long) = PeriodDataResult(
	dataByTTId = mapOf(
		userId to PeriodData(
			ttId = userId,
			absenceChecked = false,
			studentIds = emptyList(),
			absences = listOf(classRegisterAbsence(userId)),
			classRegEvents = listOf(classRegisterEvent(userId)),
			exemptions = emptyList(),
			prioritizedAttendances = emptyList(),
			text = null,
			topic = null,
			homeWorks = emptyList(),
			seatingPlan = null,
			classRoles = emptyList(),
			can = emptyList(),
		)
	),
	referencedStudents = emptyList(),
)

private class FakeTimetableRepository(
	private val periods: CachedSource<TimetableRepository.TimetableParams, List<Period>>,
	private val periodData: CachedSource<Set<Period>, PeriodDataResult>,
) : TimetableRepository {
	override fun timetableSource(user: User?): CachedSource<TimetableRepository.TimetableParams, List<Period>> = periods
	override fun periodDataSource(): CachedSource<Set<Period>, PeriodDataResult> = periodData
	override suspend fun postLessonTopic(periodId: Long, lessonTopic: String): Result<Boolean> = UnsupportedOperationException().let { Result.failure(it) }
	override suspend fun postHomework(periodId: Long, lessonId: Long, text: String, remark: String, startDate: String?, endDate: String?): Result<Unit> = UnsupportedOperationException().let { Result.failure(it) }
	override suspend fun postClassRegEvent(periodId: Long, reasonId: Long, text: String, elementId: Long?, elementTypeId: Long?, date: String, startTime: String): Result<Unit> = UnsupportedOperationException().let { Result.failure(it) }
	override suspend fun postAbsence(
		periodId: Long, studentId: Long, startTime: kotlinx.datetime.LocalTime, endTime: kotlinx.datetime.LocalTime
	): Result<List<StudentAbsence>> = UnsupportedOperationException().let { Result.failure(it) }
	override suspend fun deleteAbsence(absenceId: Long): Result<Boolean> = UnsupportedOperationException().let { Result.failure(it) }
	override suspend fun postAbsencesChecked(periodIds: Set<Long>): Result<Unit> = UnsupportedOperationException().let { Result.failure(it) }
}

private class ClassRegisterFakes(provider: MutableCurrentUserProvider) {
	val periods = classRegisterHarness<TimetableRepository.TimetableParams, List<Period>>(provider) { listOf(classRegisterPeriod(it)) }
	val periodData = classRegisterHarness<Set<Period>, PeriodDataResult>(provider) { classRegisterPeriodData(it) }

	fun repository() = FakeTimetableRepository(periods.source.cachedSource(), periodData.source.cachedSource())
}

/** Kotlin non-null parameters reject Mockito's null matcher return, so supply a dummy value after registering the matcher. */
private fun anyDate(): kotlinx.datetime.LocalDate =
	Mockito.any(kotlinx.datetime.LocalDate::class.java) ?: kotlinx.datetime.LocalDate(2026, 1, 1)

private fun anyRequest(): SaaDataRequestDto =
	Mockito.any(SaaDataRequestDto::class.java) ?: SaaDataRequestDto()

private fun classRegisterRepository(provider: MutableCurrentUserProvider, fakes: ClassRegisterFakes): ClassRegisterRepository {
	val userRepository = Mockito.mock(UserRepository::class.java)
	Mockito.`when`(userRepository.currentUser).thenAnswer { provider.currentUser }

	val publicClassRegApi = Mockito.mock(PublicClassRegApi::class.java)
	runBlocking {
		Mockito.`when`(
			publicClassRegApi.getClassregEvents(
				Mockito.anyString(),
				anyDate(),
				anyDate(),
			)
		).thenReturn(emptyList())
	}

	val classRegApi = Mockito.mock(ClassRegApi::class.java)
	runBlocking {
		Mockito.`when`(
			classRegApi.getClassregData(
				Mockito.anyString(),
				Mockito.anyLong(),
				anyDate(),
				anyDate(),
				Mockito.nullable(String::class.java),
				Mockito.nullable(String::class.java),
			)
		).thenReturn(GetClassregDataResult())
	}

	val saaApi = Mockito.mock(StudentAbsenceAdminApi::class.java)
	runBlocking {
		Mockito.`when`(saaApi.getMeta(Mockito.anyString(), Mockito.anyString())).thenReturn(SaaMetaDataDto())
		Mockito.`when`(saaApi.getAbsences(Mockito.anyString(), Mockito.anyString(), anyRequest())).thenAnswer { invocation ->
			val request = invocation.getArgument<SaaDataRequestDto>(2)
			val userId = request.studentId ?: 0L
			SaaDataResponseDto(
				absences = listOf(
					SaaAbsenceDto(
						id = userId,
						student = SaaStudentDto(id = userId, name = "absence-$userId"),
						text = "absence-$userId",
					)
				)
			)
		}
	}
	val saaApiFactory = Mockito.mock(SaaApiFactory::class.java)
	runBlocking {
		Mockito.`when`(saaApiFactory.create()).thenReturn(saaApi)
		Mockito.`when`(saaApiFactory.bearerToken()).thenReturn("token")
		Mockito.`when`(saaApiFactory.restApiUrl()).thenReturn("https://example.invalid")
	}

	return RestClassRegisterRepository(
		userRepository = userRepository,
		timetableRepository = fakes.repository(),
		masterDataRepository = DefaultMasterDataRepository(),
		publicClassRegApi = publicClassRegApi,
		saaApiFactory = saaApiFactory,
		classRegApi = classRegApi,
	)
}

class ClassRegisterCacheIsolationTest {
	@Test
	fun `class register event caches are keyed by user and do not leak entries`() = runBlocking {
		val provider = MutableCurrentUserProvider(testUser(1L))
		val fakes = ClassRegisterFakes(provider)
		val repository = classRegisterRepository(provider, fakes)

		val forA = repository.loadEvents(testToday, testToday).getOrThrow()
		provider.currentUser = testUser(2L)
		val forB = repository.loadEvents(testToday, testToday).getOrThrow()

		assertEquals(listOf("event-1"), forA.entries.map { it.text })
		assertEquals(listOf("event-2"), forB.entries.map { it.text })
		assertNotEquals(forA, forB)
		assertEquals(1L, fakes.periods.cache.puts.first().additionalKey)
		assertEquals(2L, fakes.periods.cache.puts.last().additionalKey)
		assertEquals(1L, fakes.periodData.cache.puts.first().additionalKey)
		assertEquals(2L, fakes.periodData.cache.puts.last().additionalKey)
	}

	@Test
	fun `switching active user keeps the background class register cache`() = runBlocking {
		val provider = MutableCurrentUserProvider(testUser(1L))
		val fakes = ClassRegisterFakes(provider)
		val repository = classRegisterRepository(provider, fakes)

		val forA = repository.loadEvents(testToday, testToday).getOrThrow()
		val putsAfterA = fakes.periods.cache.puts.toList() to fakes.periodData.cache.puts.toList()
		provider.currentUser = testUser(2L)
		val forB = repository.loadEvents(testToday, testToday).getOrThrow()

		assertEquals(listOf("event-2"), forB.entries.map { it.text })
		assertTrue(fakes.periods.cache.puts.drop(putsAfterA.first.size).all { it.additionalKey == 2L })
		assertTrue(fakes.periodData.cache.puts.drop(putsAfterA.second.size).all { it.additionalKey == 2L })

		provider.currentUser = testUser(1L)
		val periodsBeforeReturn = fakes.periods.cache.puts.toList()
		val periodDataBeforeReturn = fakes.periodData.cache.puts.toList()
		assertEquals(forA, repository.loadEvents(testToday, testToday).getOrThrow())
		assertTrue(fakes.periods.cache.puts.drop(periodsBeforeReturn.size).all { it.additionalKey == 1L })
		assertTrue(fakes.periodData.cache.puts.drop(periodDataBeforeReturn.size).all { it.additionalKey == 1L })
	}
}
