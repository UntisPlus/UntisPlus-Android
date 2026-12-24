package com.deelabs.untisplus.ui.pages.infocenter

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.deelabs.untisplus.api.model.response.OfficeHourRegistrationsResult
import com.deelabs.untisplus.api.model.untis.Person
import com.deelabs.untisplus.api.model.untis.classreg.Exam
import com.deelabs.untisplus.api.model.untis.classreg.HomeWork
import com.deelabs.untisplus.api.model.untis.absence.StudentAbsence
import com.deelabs.untisplus.api.model.untis.enumeration.ElementType
import com.deelabs.untisplus.api.model.untis.enumeration.Right
import com.deelabs.untisplus.api.model.untis.timetable.OfficeHour
import com.deelabs.untisplus.api.model.untis.timetable.Period
import com.deelabs.untisplus.data.repository.ChildSelectionRepository
import com.deelabs.untisplus.data.repository.MessagePermissions
import com.deelabs.untisplus.data.repository.MessageRecipientFilter
import com.deelabs.untisplus.data.repository.MessageRecipientFilterItem
import com.deelabs.untisplus.data.repository.MessageRecipientItem
import com.deelabs.untisplus.data.repository.MessageRecipientOptions
import com.deelabs.untisplus.data.repository.LocalAbsenceNotesRepository
import com.deelabs.untisplus.data.repository.MasterDataRepository
import com.deelabs.untisplus.data.repository.ProxyRepository
import com.deelabs.untisplus.data.repository.StudentDirectoryRepository
import com.deelabs.untisplus.data.repository.TimetableRepository
import com.deelabs.untisplus.data.repository.UserRepository
import com.deelabs.untisplus.data.repository.UserSettingsRepository
import com.deelabs.untisplus.domain.GetAbsencesUseCase
import com.deelabs.untisplus.domain.GetExamsUseCase
import com.deelabs.untisplus.domain.GetHomeworkUseCase
import com.deelabs.untisplus.domain.GetMessagesOfDayUseCase
import com.deelabs.untisplus.domain.GetMessagesUseCase
import com.deelabs.untisplus.domain.GetOfficeHourRegistrationsUseCase
import com.deelabs.untisplus.domain.GetOfficeHoursUseCase
import com.deelabs.untisplus.model.rest.DraftMessage
import com.deelabs.untisplus.model.rest.Message
import com.deelabs.untisplus.model.rest.RecipientsPersonGroup
import com.deelabs.untisplus.notifications.InfoCenterNotificationController
import com.deelabs.untisplus.notifications.toMessageNotificationEntries
import com.deelabs.untisplus.notifications.toMessageOfDayNotificationEntries
import com.deelabs.untisplus.ui.navigation.AppNavigator
import com.deelabs.untisplus.ui.pages.infocenter.fragments.AbsencesUiState
import com.deelabs.untisplus.ui.pages.infocenter.fragments.EventItem
import com.deelabs.untisplus.ui.pages.infocenter.fragments.EventsUiState
import com.deelabs.untisplus.ui.pages.infocenter.fragments.MessagesUiState
import com.deelabs.untisplus.ui.pages.infocenter.fragments.OfficeHourRegistrationUiState
import com.deelabs.untisplus.ui.pages.infocenter.fragments.OfficeHoursUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import crocodile8.universal_cache.FromCache
import kotlinx.datetime.toJavaLocalDateTime
import kotlinx.datetime.toKotlinLocalDate
import kotlinx.datetime.toKotlinLocalDateTime

class InfoCenterViewModel constructor(
	private val userRepository: UserRepository,
	internal val masterDataRepository: MasterDataRepository,
	private val navigator: AppNavigator,
	internal val userSettingsRepository: UserSettingsRepository,
	private val getMessages: GetMessagesUseCase,
	getMessagesOfDay: GetMessagesOfDayUseCase,
	private val getExams: GetExamsUseCase,
	private val getHomework: GetHomeworkUseCase,
	private val getAbsences: GetAbsencesUseCase,
	getOfficeHours: GetOfficeHoursUseCase,
	getOfficeHourRegistrations: GetOfficeHourRegistrationsUseCase,
	private val proxyRepository: ProxyRepository,
	private val studentDirectoryRepository: StudentDirectoryRepository,
	private val localAbsenceNotesRepository: LocalAbsenceNotesRepository,
	private val childSelectionRepository: ChildSelectionRepository,
	private val timetableRepository: TimetableRepository,
	private val infoCenterNotificationController: InfoCenterNotificationController,
) : ViewModel() {
	private val excuseStatuses = masterDataRepository.userData?.excuseStatuses ?: emptyList()

	/** Reasons available for creating/editing an absence. */
	private val absenceReasons = masterDataRepository.userData?.absenceReasons ?: emptyList()

	private companion object {
		const val ONE_HOUR = 60 * 60 * 1000L
	}

	/** Children available to a parent/guardian account. */
	val children: List<Person>
		get() = userRepository.currentUser?.userData?.children?.filterNotNull().orEmpty()

	private val isParent: Boolean
		get() = userRepository.currentUser?.userData?.isParentAccount() == true

	private val isStudentLike: Boolean
		get() {
			val userData = userRepository.currentUser?.userData ?: return false
			return userData.elemType == ElementType.STUDENT ||
				userData.elemType == ElementType.PARENT ||
				userData.elemType == ElementType.LEGAL_GUARDIAN ||
				userData.elemType == ElementType.APPRENTICE_REPRESENTATIVE
		}

	val selectedChildId: StateFlow<Long?> = childSelectionRepository.selectedChildId

	/** Whether UntisPlus-only proxy features apply (general compatibility). */
	val proxyAvailable: Boolean
		get() = proxyRepository.isUntisPlusSupported

	val canUseHomeworkFlags: Boolean
		get() = proxyRepository.canUseHomeworkFlags

	/** Absence notes are always available locally; proxy adds optional server sync. */
	val canUseAbsenceNotes: Boolean
		get() = true

	/**
	 * Optimistic local overlay of homework "done" flags so the checkbox flips
	 * immediately; the proxy's injected value wins once the list is reloaded.
	 */
	private val homeworkDoneOverrides = MutableStateFlow<Map<Long, Boolean>>(emptyMap())

	/** Optimistic local overlay of absence notes, keyed by absence id. */
	private val absenceNoteOverrides = MutableStateFlow<Map<Long, String?>>(emptyMap())

	/** Locally applied create/update results, keyed by absence id, until the cache is refreshed. */
	private val absenceUpdates = MutableStateFlow<Map<Long, StudentAbsence>>(emptyMap())

	/** Server-side values from the proxy, used when there is no local override. */
	private val proxyHomeworkFlags = MutableStateFlow<Map<Long, Boolean>>(emptyMap())
	private val proxyAbsenceNotes = MutableStateFlow<Map<Long, String?>>(emptyMap())
	private val localAbsenceNotes = MutableStateFlow<Map<Long, String>>(emptyMap())

	init {
		if (isParent && childSelectionRepository.selectedChildId.value !in children.map { it.id })
			childSelectionRepository.selectChild(children.first().id)

		userRepository.currentUser?.id?.let { userId ->
			localAbsenceNotes.value = localAbsenceNotesRepository.load(userId)
		}
		if (canUseHomeworkFlags || proxyRepository.canUseAbsenceNotes) {
			viewModelScope.launch { loadProxyState() }
		}
	}

	fun selectChild(id: Long?) = childSelectionRepository.selectChild(id)

	/** Resolves a child's class for the office-hours request; -1 keeps the account default. */
	private suspend fun officeHoursClassId(childId: Long?): Long {
		val childId = childId ?: return -1L
		val user = userRepository.currentUser ?: return -1L
		val periods = runCatching {
			timetableRepository.timetableSource().get(
				TimetableRepository.TimetableParams(childId, ElementType.STUDENT, java.time.LocalDate.now().toKotlinLocalDate()),
				FromCache.CACHED_THEN_LOAD,
				maxAge = ONE_HOUR,
				additionalKey = user.id
			).last()
		}.getOrDefault(emptyList<Period>())
		return periods.firstNotNullOfOrNull { period ->
			period.elements.firstOrNull { it.type == ElementType.CLASS }?.id
		} ?: user.userData.klassenIds.firstOrNull() ?: -1L
	}

	private suspend fun loadProxyState() {
		if (canUseHomeworkFlags) loadHomeworkFlags()
		if (proxyRepository.canUseAbsenceNotes) loadAbsenceNotes()
	}

	private suspend fun loadHomeworkFlags() {
		runCatching { proxyRepository.homeworkFlags() }
			.onSuccess { flags ->
				proxyHomeworkFlags.value = flags.flags.associate { it.homeworkId to it.done }
			}
	}

	private suspend fun loadAbsenceNotes() {
		runCatching { proxyRepository.absenceNotes() }
			.onSuccess { notes ->
				proxyAbsenceNotes.value = notes.notes.associate { it.absenceKey to it.note }
			}
	}

	// Student/parent own-absence flow (getStudentAbsences2017). Teacher absences are handled
	// separately via the dedicated Teacher Absences screen/analytics.
	val shouldShowAbsences: Boolean
		get() = isStudentLike && Right.R_MY_ABSENCES in userRepository.currentUser!!.userData.rights
	val shouldShowAbsencesAdd: Boolean
		get() = Right.W_OWN_ABSENCE in userRepository.currentUser!!.userData.rights
	val shouldShowAbsencesAddReason: Boolean
		get() = Right.W_OWN_ABSENCEREASON in userRepository.currentUser!!.userData.rights
	val shouldShowExcuseEdit: Boolean
		get() = Right.W_EXCUSE in userRepository.currentUser!!.userData.rights

	val shouldShowOfficeHours: Boolean
		get() = Right.R_OFFICEHOURS in userRepository.currentUser!!.userData.rights

	val messagesState: StateFlow<MessagesUiState> = combine(
		getMessagesOfDay(),
		if (userRepository.currentUser!!.anonymous) flowOf(Result.success(emptyList())) else getMessages(),
		if (userRepository.currentUser!!.anonymous) flowOf(Result.success(emptyList())) else getMessages.sent(),
		if (userRepository.currentUser!!.anonymous) flowOf(Result.success(emptyList())) else getMessages.drafts(),
	) { messagesOfDay, inbox, sent, drafts ->
		MessagesUiState.Success(messagesOfDay = messagesOfDay, messages = inbox, sent = sent, drafts = drafts)
	}.onEach { state ->
		if (state.messagesOfDay.isFailure && state.messages.isFailure) return@onEach
		val userId = userRepository.currentUser?.id ?: return@onEach
		val entries = buildList {
			state.messagesOfDay.getOrNull()?.let { addAll(it.toMessageOfDayNotificationEntries()) }
			state.messages.getOrNull()?.let { addAll(it.toMessageNotificationEntries()) }
		}
		infoCenterNotificationController.onMessagesRefreshed(userId, entries)
	}.stateIn(
		scope = viewModelScope,
		started = SharingStarted.WhileSubscribed(5_000),
		initialValue = MessagesUiState.Loading
	)

	private val _selectedMessage = MutableStateFlow<Message?>(null)
	val selectedMessage: StateFlow<Message?> = _selectedMessage
	private val _selectedMessageContent = MutableStateFlow<String?>(null)
	val selectedMessageContent: StateFlow<String?> = _selectedMessageContent

	/** Full message returned by the detail endpoint (includes attachments, recipients, reply history, ...). */
	private val _selectedMessageDetails = MutableStateFlow<Message?>(null)
	val selectedMessageDetails: StateFlow<Message?> = _selectedMessageDetails

	private val _messageActionError = MutableStateFlow<String?>(null)
	val messageActionError: StateFlow<String?> = _messageActionError.asStateFlow()

	private val _composeVisible = MutableStateFlow(false)
	val composeVisible: StateFlow<Boolean> = _composeVisible.asStateFlow()

	private val _composeDraft = MutableStateFlow<DraftMessage?>(null)
	val composeDraft: StateFlow<DraftMessage?> = _composeDraft.asStateFlow()

	private val _recipientGroups = MutableStateFlow<List<RecipientsPersonGroup>>(emptyList())
	val recipientGroups: StateFlow<List<RecipientsPersonGroup>> = _recipientGroups.asStateFlow()

	private val _recipientOptions = MutableStateFlow<List<String>>(emptyList())
	val recipientOptions: StateFlow<List<String>> = _recipientOptions.asStateFlow()

	private val _recipientOption = MutableStateFlow(MessageRecipientOptions.CUSTOM)
	val recipientOption: StateFlow<String> = _recipientOption.asStateFlow()

	private val _recipientItems = MutableStateFlow<List<MessageRecipientItem>>(emptyList())
	val recipientItems: StateFlow<List<MessageRecipientItem>> = _recipientItems.asStateFlow()

	/** All recipients loaded for the current option/filter, used for reliable local search. */
	private val _recipientBaseItems = MutableStateFlow<List<MessageRecipientItem>>(emptyList())

	private val _recipientFilters = MutableStateFlow<List<MessageRecipientFilter>>(emptyList())
	val recipientFilters: StateFlow<List<MessageRecipientFilter>> = _recipientFilters.asStateFlow()

	private val _selectedRecipientFilters = MutableStateFlow<Map<String, MessageRecipientFilterItem>>(emptyMap())
	val selectedRecipientFilters: StateFlow<Map<String, MessageRecipientFilterItem>> = _selectedRecipientFilters.asStateFlow()

	private val _messagePermissions = MutableStateFlow(MessagePermissions())
	val messagePermissions: StateFlow<MessagePermissions> = _messagePermissions.asStateFlow()

	fun onMessageActionErrorDismiss() {
		_messageActionError.value = null
	}

	fun onComposeClick() {
		openCompose(null)
	}

	fun onDraftClick(draft: DraftMessage) {
		viewModelScope.launch {
			val fullDraft = runCatching { getMessages.getDraft(draft.id) }
				.onFailure(::reportMessageActionError)
				.getOrNull()
			openCompose(fullDraft ?: draft)
		}
	}

	private fun openCompose(draft: DraftMessage?) {
		_selectedMessage.value = null
		_composeDraft.value = draft
		_composeVisible.value = true
		viewModelScope.launch {
			val permissions = runCatching { getMessages.getMessagesPermissions() }.getOrDefault(MessagePermissions())
			_messagePermissions.value = permissions
			val options = permissions.recipientOptions
			_recipientOptions.value = options
			val option = draft?.recipientOption?.takeIf { it in options }
				?: options.firstOrNull { it == MessageRecipientOptions.PARENTS }
				?: options.firstOrNull()
				?: MessageRecipientOptions.CUSTOM
			selectRecipientOption(option)
		}
	}

	fun onRecipientOptionSelected(option: String) {
		viewModelScope.launch { selectRecipientOption(option) }
	}

	private suspend fun selectRecipientOption(option: String) {
		_recipientOption.value = option
		_selectedRecipientFilters.value = emptyMap()
		val filters = getMessages.getRecipientFilters(option)
		_recipientFilters.value = filters
		val base = runCatching { getMessages.getRecipients(option) }
			.getOrElse {
				runCatching { getMessages.getRecipientGroups() }
					.getOrDefault(emptyList())
					.flatMap { group -> group.persons.orEmpty() }
					.mapNotNull { recipient ->
						val id = recipient.userId ?: recipient.personId ?: recipient.id ?: return@mapNotNull null
						MessageRecipientItem(
							key = id.toString(),
							displayName = recipient.displayName ?: id.toString(),
							subtitle = recipient.className ?: recipient.subtitle,
							userIds = listOf(id),
						)
					}
			}
		val enrichedBase = if (option == MessageRecipientOptions.STUDENTS) {
			base.map { item ->
				val className = studentDirectoryRepository.classOf(item.userIds.firstOrNull() ?: -1L)
				if (item.subtitle.isNullOrBlank() && className != null) item.copy(subtitle = className) else item
			}
		} else base
		val merged = if (option == MessageRecipientOptions.STUDENTS) enrichedBase + directoryStudentItems(enrichedBase) else enrichedBase
		_recipientBaseItems.value = merged
		_recipientItems.value = merged
	}

	/** Students known from master data/official search endpoints but missing from the messenger sections response. */
	private suspend fun directoryStudentItems(existing: List<MessageRecipientItem>): List<MessageRecipientItem> {
		if (studentDirectoryRepository.studentInfo.value.isEmpty()) {
			runCatching { studentDirectoryRepository.loadStudents() }
		}
		val existingIds = existing.flatMap { it.userIds }.toSet()
		return studentDirectoryRepository.studentInfo.value
			.filterKeys { it !in existingIds }
			.map { (id, info) ->
				MessageRecipientItem(
					key = "student:$id",
					displayName = info.fullName,
					subtitle = info.className,
					userIds = listOf(id),
				)
			}
	}

	fun onRecipientSearch(searchText: String) {
		viewModelScope.launch {
			val option = _recipientOption.value
			val activeFilters = activeRecipientFilters()
			val isCustomRoles = option == MessageRecipientOptions.CUSTOM || option in MessageRecipientOptions.colleagueOptions
			val query = searchText.trim()
			val base = _recipientBaseItems.value
			val directoryMatches = if (option == MessageRecipientOptions.STUDENTS && query.isNotBlank()) {
				runCatching { studentDirectoryRepository.searchStudents(query) }
					.getOrDefault(emptyList())
					.map { info ->
						MessageRecipientItem(
							key = "student:${info.id}",
							displayName = info.fullName,
							subtitle = info.className,
							userIds = listOf(info.id),
						)
					}
			} else emptyList()
			val localMatches = (if (option == MessageRecipientOptions.STUDENTS && query.isNotBlank())
				base + directoryStudentItems(base)
			else base).filter { it.matches(query) }
			val remote = runCatching {
				when {
					isCustomRoles || activeFilters.isNotEmpty() ->
						getMessages.filterAndSearchRecipients(option, activeFilters, query)
					query.isBlank() -> getMessages.getRecipients(option)
					else -> getMessages.searchRecipients(option, query)
				}
			}.getOrDefault(emptyList())
			// Always keep local matches: server search may fail (403/empty) even when
			// the person is present in the loaded recipient list.
			_recipientItems.value = (remote + localMatches + directoryMatches).distinctBy { it.key }
			if (query.isBlank() && remote.isNotEmpty()) {
				_recipientBaseItems.value = if (option == MessageRecipientOptions.STUDENTS)
					remote + directoryStudentItems(remote)
				else remote
			}
		}
	}

	fun onRecipientFilterSelected(type: String, item: MessageRecipientFilterItem?) {
		viewModelScope.launch {
			_selectedRecipientFilters.update { current ->
				if (item == null) current - type else current + (type to item)
			}
			val activeFilters = activeRecipientFilters()
			val results = if (activeFilters.isEmpty())
				getMessages.getRecipients(_recipientOption.value)
			else
				getMessages.filterAndSearchRecipients(_recipientOption.value, activeFilters, "")
			val merged = if (_recipientOption.value == MessageRecipientOptions.STUDENTS)
				results + directoryStudentItems(results)
			else results
			_recipientBaseItems.value = merged
			_recipientItems.value = merged
		}
	}

	private fun MessageRecipientItem.matches(query: String): Boolean {
		if (query.isBlank()) return true
		val q = query.lowercase()
		return displayName.lowercase().contains(q) ||
			subtitle?.lowercase()?.contains(q) == true ||
			tags.any { it.lowercase().contains(q) }
	}

	private fun activeRecipientFilters(): List<MessageRecipientFilter> {
		val selections = _selectedRecipientFilters.value
		return _recipientFilters.value.mapNotNull { filter ->
			val item = selections[filter.type] ?: return@mapNotNull null
			filter.copy(items = listOf(item))
		}
	}

	fun onComposeDismiss() {
		_composeVisible.value = false
		_composeDraft.value = null
	}

	fun onSendMessage(
		subject: String,
		content: String,
		recipientIds: List<Long>,
		forbidReply: Boolean,
		requestReadConfirmation: Boolean,
		attachments: List<com.deelabs.untisplus.data.repository.MessageAttachmentFile> = emptyList(),
		recipientOption: String = MessageRecipientOptions.CUSTOM,
		recipientGroupIds: List<String> = emptyList(),
		copyToStudent: Boolean? = null,
	) {
		val draftId = _composeDraft.value?.id
		viewModelScope.launch {
			runCatching {
				getMessages.sendMessage(
					subject = subject,
					content = content,
					recipientIds = recipientIds,
					forbidReply = forbidReply,
					requestReadConfirmation = requestReadConfirmation,
					draftId = draftId,
					attachments = attachments,
					recipientOption = recipientOption,
					recipientGroupIds = recipientGroupIds,
					copyToStudent = copyToStudent,
				)
			}.onSuccess {
				_composeVisible.value = false
				_composeDraft.value = null
			}.onFailure { reportMessageActionError(it) }
		}
	}

	fun onSaveDraft(
		subject: String,
		content: String,
		recipientIds: List<Long>,
		forbidReply: Boolean,
		requestReadConfirmation: Boolean,
		attachments: List<com.deelabs.untisplus.data.repository.MessageAttachmentFile> = emptyList(),
		recipientOption: String = MessageRecipientOptions.CUSTOM,
		recipientGroupIds: List<String> = emptyList(),
		copyToStudent: Boolean? = null,
	) {
		val draftId = _composeDraft.value?.id
		viewModelScope.launch {
			runCatching {
				getMessages.saveDraft(
					subject = subject,
					content = content,
					recipientIds = recipientIds,
					forbidReply = forbidReply,
					requestReadConfirmation = requestReadConfirmation,
					draftId = draftId,
					attachments = attachments,
					recipientOption = recipientOption,
					recipientGroupIds = recipientGroupIds,
					copyToStudent = copyToStudent,
				)
			}.onSuccess {
				_composeVisible.value = false
				_composeDraft.value = null
			}.onFailure { reportMessageActionError(it) }
		}
	}

	fun onMessageClicked(message: Message) {
		_selectedMessage.value = message
		_selectedMessageContent.value = null
		_selectedMessageDetails.value = null
		viewModelScope.launch {
			getMessages(message.id)
				.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
				.collect { result ->
					result?.fold(
						onSuccess = {
							_selectedMessageDetails.value = it
							_selectedMessageContent.value = it.content
						},
						onFailure = {
							_selectedMessage.value = null
						} // TODO: Instead of having `null` as loading, use a sealed class to handle error responses as well.
					)
				}
		}
	}

	fun onMessageDismiss() {
		_selectedMessage.value = null
		_selectedMessageContent.value = null
		_selectedMessageDetails.value = null
	}

	fun onMessageReply(subject: String, content: String) {
		val id = _selectedMessage.value?.id ?: return
		viewModelScope.launch {
			runCatching { getMessages.replyToMessage(id, content, subject) }
				.onFailure { reportMessageActionError(it) }
			onMessageDismiss()
		}
	}

	fun onMessageDelete() {
		val id = _selectedMessage.value?.id ?: return
		viewModelScope.launch {
			runCatching { getMessages.deleteMessage(id) }
				.onFailure { reportMessageActionError(it) }
			onMessageDismiss()
		}
	}

	fun onMessageConfirmRead() {
		val id = _selectedMessage.value?.id ?: return
		viewModelScope.launch {
			runCatching { getMessages.confirmMessageRead(id) }
				.onFailure { reportMessageActionError(it) }
			onMessageDismiss()
		}
	}

	fun onMessageRevoke() {
		val id = _selectedMessage.value?.id ?: return
		viewModelScope.launch {
			runCatching { getMessages.revokeMessage(id) }
				.onFailure { reportMessageActionError(it) }
			onMessageDismiss()
		}
	}

	private fun reportMessageActionError(throwable: Throwable) {
		_messageActionError.value = throwable.message
			?.takeIf { it.isNotBlank() }
			?: throwable::class.simpleName
			?: "Unknown error"
	}

	private data class EventElement(val id: Long, val type: ElementType, val name: String?)
	private data class ChildEvents(
		val exams: Result<List<Exam>>,
		val homework: Result<List<HomeWork>>
	)

	/** Parent accounts query each child as a STUDENT; everyone else uses their own element. */
	private val eventElements: List<EventElement>
		get() {
			val user = userRepository.currentUser!!
			return if (isParent)
				children.map { EventElement(it.id, ElementType.STUDENT, it.fullName()) }
			else
				listOf(EventElement(user.userData.elemId, user.userData.elemType ?: ElementType.STUDENT, null))
		}

	private fun eventsFor(element: EventElement): Flow<ChildEvents> = combine(
		getExams(element.id, element.type),
		getHomework(element.id, element.type),
		homeworkDoneOverrides,
		proxyHomeworkFlags
	) { exams, homework, overrides, remoteFlags ->
		ChildEvents(
			exams = exams,
			homework = homework.map { list ->
				list.map { item ->
					item.copy(done = overrides[item.id] ?: remoteFlags[item.id] ?: item.done)
				}
			}
		)
	}

	private fun <T> aggregateEvents(
		elements: List<EventElement>,
		results: List<ChildEvents>,
		selector: (ChildEvents) -> Result<List<T>>
	): Result<List<EventItem<T>>> {
		val successful = results.mapIndexedNotNull { index, result ->
			selector(result).getOrNull()?.map { EventItem(it, elements[index].name) }
		}
		return if (successful.isEmpty())
			selector(results.first()).map { emptyList() }
		else
			Result.success(successful.flatten())
	}

	/** `null` is the All page; child ids map to their own page. */
	val eventsPages: StateFlow<Map<Long?, EventsUiState>> = run {
		val elements = eventElements
		if (elements.isEmpty())
			flowOf<Map<Long?, EventsUiState>>(mapOf(null to EventsUiState.Loading))
		else
			combine(elements.map(::eventsFor)) { values ->
				val results = values.map { it as ChildEvents }
				buildMap<Long?, EventsUiState> {
					put(
						null,
						EventsUiState.Success(
							exams = aggregateEvents(elements, results) { it.exams },
							homework = aggregateEvents(elements, results) { it.homework }
						)
					)
					elements.forEachIndexed { index, element ->
						put(
							element.id,
							EventsUiState.Success(
								exams = results[index].exams.map { list -> list.map { EventItem(it) } },
								homework = results[index].homework.map { list -> list.map { EventItem(it) } }
							)
						)
					}
				}
			}
	}.stateIn(
		scope = viewModelScope,
		started = SharingStarted.WhileSubscribed(5_000),
		initialValue = emptyMap()
	)

	/** Toggles a homework "done" flag via the proxy, optimistically. */
	fun setHomeworkDone(item: HomeWork, done: Boolean) {
		if (!proxyRepository.canUseHomeworkFlags) return
		homeworkDoneOverrides.update { it + (item.id to done) }
		viewModelScope.launch {
			runCatching { proxyRepository.setHomeworkDone(item.id, done) }
				.onSuccess { loadHomeworkFlags() }
				.onFailure { homeworkDoneOverrides.update { it - item.id } }
		}
	}

	val absencesState: StateFlow<AbsencesUiState> = combine(
		if (!shouldShowAbsences) emptyFlow() else getAbsences(),
		absenceNoteOverrides,
		proxyAbsenceNotes,
		localAbsenceNotes,
		absenceUpdates
	) { result, noteOverrides, remoteNotes, storedLocalNotes, updates ->
		AbsencesUiState.Success(
			result.map { list ->
				val merged = list
					.associateBy { it.id }
					.toMutableMap()
					.apply { putAll(updates) }
					.values
					.map { absence ->
						when {
							noteOverrides.containsKey(absence.id) ->
								absence.copy(note = noteOverrides[absence.id])
							remoteNotes.containsKey(absence.id) ->
								absence.copy(note = remoteNotes[absence.id])
							storedLocalNotes.containsKey(absence.id) ->
								absence.copy(note = storedLocalNotes[absence.id])
							else -> absence
						}
					}
				merged.sortedByDescending { it.startDateTime }
			},
			excuseStatuses,
			absenceReasons,
			shouldShowAbsencesAdd,
			shouldShowAbsencesAddReason,
			shouldShowExcuseEdit
		)
	}.stateIn(
		scope = viewModelScope,
		started = SharingStarted.WhileSubscribed(5_000),
		initialValue = AbsencesUiState.Loading
	)

	/**
	 * Creates (when [absence] is null) or updates an own absence.
	 * [studentId] defaults to the selected child, then to the logged-in student.
	 */
	fun submitOwnAbsence(
		absence: StudentAbsence?,
		studentId: Long?,
		startDateTime: java.time.LocalDateTime,
		endDateTime: java.time.LocalDateTime,
		text: String,
		absenceReasonId: Long
	) {
		if (!shouldShowAbsencesAdd) return
		val resolvedStudentId = studentId
			?: childSelectionRepository.selectedChildId.value
			?: userRepository.currentUser?.userData
				?.takeIf { it.elemType == ElementType.STUDENT }
				?.elemId
			?: return
		viewModelScope.launch {
			getAbsences.submitOwnAbsence(
				absenceId = absence?.id ?: 0L,
				studentId = resolvedStudentId,
				startDateTime = startDateTime.toKotlinLocalDateTime(),
				endDateTime = endDateTime.toKotlinLocalDateTime(),
				text = text,
				absenceReasonId = absenceReasonId
			).onSuccess { updated ->
				absenceUpdates.update { it + (updated.id to updated) }
			}
		}
	}

	/** Sets the excuse status of an absence. */
	fun submitExcuse(absence: StudentAbsence, excuseStatusId: Long, text: String) {
		if (!shouldShowExcuseEdit) return
		viewModelScope.launch {
			getAbsences.submitExcuse(
				absenceId = absence.id,
				excuseStatusId = excuseStatusId,
				text = text
			).onSuccess { updated ->
				absenceUpdates.update { it + (updated.id to updated) }
			}
		}
	}

	/** Saves (or clears, when blank) an absence note locally, and to the proxy if enabled. */
	fun setAbsenceNote(item: StudentAbsence, note: String) {
		val trimmed = note.trim()
		absenceNoteOverrides.update { it + (item.id to trimmed.ifEmpty { null }) }
		userRepository.currentUser?.id?.let { userId ->
			localAbsenceNotesRepository.save(userId, item.id, trimmed)
			localAbsenceNotes.update { current ->
				if (trimmed.isEmpty()) current - item.id else current + (item.id to trimmed)
			}
		}
		if (!proxyRepository.canUseAbsenceNotes) return
		viewModelScope.launch {
			runCatching { proxyRepository.setAbsenceNote(item.id, trimmed) }
				.onSuccess { loadAbsenceNotes() }
				.onFailure { absenceNoteOverrides.update { it - item.id } }
		}
	}

	private suspend fun officeHoursClassIds(): List<Long> {
		if (!isParent) return listOf(-1L)
		val ids = children.map { officeHoursClassId(it.id) }.distinct()
		return ids.ifEmpty { listOf(-1L) }
	}

	private fun aggregateOfficeHours(results: List<Result<List<OfficeHour>>>): Result<List<OfficeHour>> {
		val successful = results.mapNotNull { it.getOrNull() }
		return if (successful.isEmpty())
			results.first().map { emptyList() }
		else
			Result.success(
				successful.flatten()
					.distinctBy { it.id }
					.sortedBy { it.startDateTime.toJavaLocalDateTime() }
			)
	}

	/** One combined list, covering every child for parent accounts. */
	val officeHoursState: StateFlow<OfficeHoursUiState> =
		(if (!shouldShowOfficeHours) emptyFlow<Result<List<OfficeHour>>>()
		else flow { emit(officeHoursClassIds()) }
			.flatMapLatest { classIds ->
				combine(classIds.map { klasseId -> getOfficeHours(klasseId) }) { results ->
					aggregateOfficeHours(results.map { it as Result<List<OfficeHour>> })
				}
			})
			.map(OfficeHoursUiState::Success)
			.stateIn(
				scope = viewModelScope,
				started = SharingStarted.WhileSubscribed(5_000),
				initialValue = OfficeHoursUiState.Loading
			)

	private val _selectedOfficeHour = MutableStateFlow<OfficeHour?>(null)
	val selectedOfficeHour: StateFlow<OfficeHour?> = _selectedOfficeHour.asStateFlow()

	/** Timeslots for the tapped office hour; fetched only while a page is open. */
	val officeHourRegistrationState: StateFlow<OfficeHourRegistrationUiState> =
		_selectedOfficeHour.flatMapLatest { officeHour ->
			if (officeHour == null)
				flowOf(OfficeHourRegistrationUiState.Loading)
			else
				getOfficeHourRegistrations(officeHour)
					.map<Result<OfficeHourRegistrationsResult>, OfficeHourRegistrationUiState> {
						OfficeHourRegistrationUiState.Success(it)
					}
					.onStart { emit(OfficeHourRegistrationUiState.Loading) }
		}.stateIn(
			scope = viewModelScope,
			started = SharingStarted.WhileSubscribed(5_000),
			initialValue = OfficeHourRegistrationUiState.Loading
		)

	fun onOfficeHourSelected(officeHour: OfficeHour?) {
		_selectedOfficeHour.value = officeHour
	}

	fun onOfficeHourDismiss() = onOfficeHourSelected(null)

	fun goBack() {
		navigator.popBackStack()
	}
}
