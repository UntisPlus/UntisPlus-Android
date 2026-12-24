package com.deelabs.untisplus.data.repository

import com.deelabs.untisplus.data.cache.DiskCache
import com.deelabs.untisplus.model.rest.DraftMessage
import com.deelabs.untisplus.model.rest.DraftMessageBody
import com.deelabs.untisplus.model.rest.Message
import com.deelabs.untisplus.model.rest.MessageReplyRequest
import com.deelabs.untisplus.model.rest.MessageRequestConfirmation
import com.deelabs.untisplus.model.rest.MessagesResponse
import com.deelabs.untisplus.model.rest.RecipientsPersonGroup
import com.deelabs.untisplus.model.rest.SendMessageRequest
import com.deelabs.untisplus.modules.MessagesApiFactory
import crocodile8.universal_cache.CachedSource
import crocodile8.universal_cache.FromCache
import crocodile8.universal_cache.time.TimeProvider
import kotlinx.coroutines.flow.collect
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import kotlinx.serialization.serializer
import okio.Path

/** A file chosen by the user to attach to an outgoing message or draft. */
data class MessageAttachmentFile(
	val fileName: String,
	val mimeType: String,
	val bytes: ByteArray,
)

interface MessagesRepository {
	fun messageSource(): CachedSource<Long, Message>

	fun messagesSource(): CachedSource<Unit, MessagesResponse>

	fun messagesSentSource(): CachedSource<Unit, List<Message>>

	fun messagesDraftsSource(): CachedSource<Unit, List<DraftMessage>>

	suspend fun refreshMessages()

	suspend fun refreshSent()

	suspend fun refreshDrafts()

	suspend fun refreshMessage(id: Long)

	suspend fun confirmMessageRead(id: Long): MessageRequestConfirmation

	suspend fun deleteMessage(id: Long)

	suspend fun revokeMessage(id: Long)

	suspend fun replyToMessage(id: Long, request: MessageReplyRequest, attachments: List<MessageAttachmentFile> = emptyList()): Message?

	suspend fun getRecipientGroups(): List<RecipientsPersonGroup>

	/** Official `GET view/v1/messages/permissions` capabilities. */
	suspend fun getMessagesPermissions(): MessagePermissions

	/** Official `recipientOptions` enabled for this school (STUDENTS, PARENTS, CUSTOM, TEACHER, STAFF, REPLY). */
	suspend fun getRecipientOptions(): List<String>

	/** Recipients for a given official recipient option. */
	suspend fun getRecipients(option: String): List<MessageRecipientItem>

	/** Available filter categories for an option (class, department, role, user group). */
	suspend fun getRecipientFilters(option: String): List<MessageRecipientFilter>

	/** Search recipients by name (official `GET .../recipients/{option}/search`). */
	suspend fun searchRecipients(option: String, searchText: String): List<MessageRecipientItem>

	/** Apply official filters + search text (`POST view/v2/messages/recipients/{option}/filter`). */
	suspend fun filterAndSearchRecipients(
		option: String,
		filters: List<MessageRecipientFilter>,
		searchText: String,
	): List<MessageRecipientItem>

	suspend fun sendMessage(request: SendMessageRequest, attachments: List<MessageAttachmentFile> = emptyList()): Message?

	suspend fun getDraft(id: String): DraftMessage?

	suspend fun saveDraft(request: DraftMessageBody, attachments: List<MessageAttachmentFile> = emptyList()): DraftMessage?

	suspend fun updateDraft(id: String, request: DraftMessageBody, attachments: List<MessageAttachmentFile> = emptyList()): DraftMessage?
}

class UntisMessagesRepository constructor(
	private val messagesApiFactory: MessagesApiFactory,
	private val cacheDir: Path,
	private val timeProvider: TimeProvider,
) : MessagesRepository {
	private val json = Json {
		ignoreUnknownKeys = true
		encodeDefaults = true
	}

	private val messageSource = CachedSource(
		source = { params: Long ->
			messagesApiFactory.create().getMessage(params).body()
		},
		cache = DiskCache(cacheDir.resolve("messenger").resolve("message"), serializer()),
		timeProvider = timeProvider
	)

	private val messagesSource = CachedSource(
		source = { _: Unit ->
			messagesApiFactory.create().getMessages().body()
		},
		cache = DiskCache(cacheDir.resolve("messenger").resolve("messages"), serializer()),
		timeProvider = timeProvider
	)

	private val messagesSentSource = CachedSource(
		source = { _: Unit ->
			messagesApiFactory.create().getMessagesSent().body().sentMessages ?: emptyList()
		},
		cache = DiskCache(cacheDir.resolve("messenger").resolve("messagesSent"), serializer()),
		timeProvider = timeProvider
	)

	private val messagesDraftsSource = CachedSource(
		source = { _: Unit ->
			messagesApiFactory.create().getMessagesDrafts().body().draftMessages.orEmpty()
		},
		cache = DiskCache(cacheDir.resolve("messenger").resolve("messagesDraftsV2"), serializer()),
		timeProvider = timeProvider
	)

	override fun messageSource(): CachedSource<Long, Message> = messageSource

	override fun messagesSource(): CachedSource<Unit, MessagesResponse> = messagesSource

	override fun messagesSentSource(): CachedSource<Unit, List<Message>> = messagesSentSource

	override fun messagesDraftsSource(): CachedSource<Unit, List<DraftMessage>> = messagesDraftsSource

	override suspend fun refreshMessages() = reload(messagesSource, Unit)

	override suspend fun refreshSent() = reload(messagesSentSource, Unit)

	override suspend fun refreshDrafts() = reload(messagesDraftsSource, Unit)

	override suspend fun refreshMessage(id: Long) = reload(messageSource, id)

	private suspend fun <P : Any, T : Any> reload(source: CachedSource<P, T>, params: P) {
		runCatching { source.get(params, FromCache.NEVER).collect { } }
	}

	override suspend fun confirmMessageRead(id: Long): MessageRequestConfirmation {
		val confirmation = messagesApiFactory.create().confirmMessageRead(id).body()
		reload(messagesSource, Unit)
		reload(messageSource, id)
		return confirmation
	}

	override suspend fun deleteMessage(id: Long) {
		messagesApiFactory.create().deleteMessage(id)
		reload(messagesSource, Unit)
		reload(messagesSentSource, Unit)
		reload(messagesDraftsSource, Unit)
	}

	override suspend fun revokeMessage(id: Long) {
		messagesApiFactory.create().revokeMessage(id)
		reload(messagesSentSource, Unit)
		reload(messageSource, id)
	}

	override suspend fun replyToMessage(id: Long, request: MessageReplyRequest, attachments: List<MessageAttachmentFile>): Message? {
		val response = messagesApiFactory.create().replyWithAttachments(id, request, attachments)
		reload(messagesSentSource, Unit)
		reload(messageSource, id)
		return runCatching { response.body() }.getOrNull()
	}

	override suspend fun getRecipientGroups(): List<RecipientsPersonGroup> =
		messagesApiFactory.create().getMessagesRecipientsStaticPersons().body()

	override suspend fun sendMessage(request: SendMessageRequest, attachments: List<MessageAttachmentFile>): Message? {
		val response = messagesApiFactory.create().sendMessageWithAttachments(request, attachments)
		reload(messagesSentSource, Unit)
		reload(messagesSource, Unit)
		return runCatching { response.body() }.getOrNull()
	}

	override suspend fun getMessagesPermissions(): MessagePermissions {
		val body = runCatching { messagesApiFactory.create().getMessagesPermissions().body() }.getOrNull()
		val options = body?.recipientOptions.orEmpty()
		return MessagePermissions(
			recipientOptions = options.ifEmpty {
				listOf(MessageRecipientOptions.PARENTS, MessageRecipientOptions.TEACHER, MessageRecipientOptions.CUSTOM)
			},
			allowRequestReadConfirmation = body?.allowRequestReadConfirmation == true,
			canForbidReplies = body?.canForbidReplies == true,
			showSentTab = body?.showSentTab != false,
			showDraftsTab = body?.showDraftsTab != false,
			maxFileCount = (body?.maxFileCount ?: 1.0).toInt().coerceAtLeast(1),
			maxFileSize = (body?.maxFileSize ?: 100_000.0).toLong().coerceAtLeast(1L),
			recipientSearchMaxResult = (body?.recipientSearchMaxResult ?: 100.0).toInt().coerceAtLeast(1),
		)
	}

	override suspend fun getRecipientOptions(): List<String> = getMessagesPermissions().recipientOptions

	override suspend fun getRecipients(option: String): List<MessageRecipientItem> {
		// Official CUSTOM/STAFF routes do not support GET view/v1/messages/recipients/{option}
		// (server returns 403 FORBIDDEN); they use the v2 filter endpoint instead.
		if (option == MessageRecipientOptions.CUSTOM || option in MessageRecipientOptions.colleagueOptions) {
			return filterAndSearchRecipients(option, emptyList(), "")
		}
		if (option == MessageRecipientOptions.TEACHER) {
			val groups = runCatching { getRecipientGroups() }.getOrDefault(emptyList())
			if (groups.isNotEmpty()) {
				return groups.flatMap { group ->
					val section = group.type?.name
					group.persons.orEmpty().map { recipient ->
						recipient.toRecipientItem().copy(sectionType = section)
					}
				}.distinctBy { it.key }
			}
		}
		val response = runCatching { messagesApiFactory.create().getMessagesRecipients(option).body() }.getOrNull()
			?: return getRecipientGroups().flatMap { group ->
				group.persons.orEmpty().map { it.toRecipientItem() }
			}.distinctBy { it.key }

		val items = mutableListOf<MessageRecipientItem>()
		response.persons.orEmpty().map { it.toRecipientItem() }.let(items::addAll)
		response.sections.orEmpty().forEach { section ->
			val sectionType = section.sectionType
			section.groups.orEmpty().forEach { group ->
				val ids = group.personIds.orEmpty()
				if (ids.isNotEmpty()) {
					val key = group.groupId ?: ids.joinToString(",")
					items.add(
						MessageRecipientItem(
							key = key,
							displayName = group.title?.takeIf { it.isNotBlank() } ?: key,
							subtitle = listOfNotNull(group.subtitle, group.details).joinToString(" · ").ifBlank { null },
							userIds = ids,
							groupId = group.groupId,
							sectionType = sectionType,
						)
					)
				} else {
					group.recipients.orEmpty().map { it.toRecipientItem().copy(sectionType = sectionType) }
						.let(items::addAll)
				}
			}
		}
		return items.distinctBy { it.key }
	}

	override suspend fun getRecipientFilters(option: String): List<MessageRecipientFilter> =
		runCatching { messagesApiFactory.create().getMessagesRecipientFilters(option).body().filters.orEmpty() }
			.getOrDefault(emptyList())
			.mapNotNull { filter ->
				val type = filter.type ?: return@mapNotNull null
				MessageRecipientFilter(
					type = type,
					subFilterName = filter.subFilterName,
					items = filter.items.orEmpty().mapNotNull { item ->
						val name = item.name ?: return@mapNotNull null
						val id = item.referenceId ?: return@mapNotNull null
						MessageRecipientFilterItem(name, id)
					},
				)
			}

	override suspend fun searchRecipients(option: String, searchText: String): List<MessageRecipientItem> =
		runCatching {
			messagesApiFactory.create().searchMessagesRecipients(option, searchText)
				.body().map { it.toRecipientItem() }
		}.getOrDefault(emptyList())

	override suspend fun filterAndSearchRecipients(
		option: String,
		filters: List<MessageRecipientFilter>,
		searchText: String,
	): List<MessageRecipientItem> {
		val request = com.deelabs.untisplus.model.rest.FilterAndSearchCustomRolesRequest(
			filters = filters.map { filter ->
				com.deelabs.untisplus.model.rest.RecipientsFilter(
					type = filter.type,
					subFilterName = filter.subFilterName,
					selected = true,
					items = filter.items.map { item ->
						com.deelabs.untisplus.model.rest.RecipientsFilterItem(
							name = item.name,
							referenceId = item.referenceId,
						)
					},
				)
			},
			searchText = searchText,
		)
		return runCatching {
			messagesApiFactory.create().filterAndSearchMessagesRecipients(option, request)
				.body().users.orEmpty().map { it.toRecipientItem() }
		}.getOrDefault(emptyList())
	}

	private fun com.deelabs.untisplus.model.rest.Recipient.toRecipientItem(): MessageRecipientItem {
		val key = (userId ?: personId ?: id)?.toString() ?: displayName.orEmpty()
		return MessageRecipientItem(
			key = key,
			displayName = displayName?.takeIf { it.isNotBlank() } ?: key,
			subtitle = listOfNotNull(className?.takeIf { it.isNotBlank() }, subtitle?.takeIf { it.isNotBlank() })
				.joinToString(" · ").ifBlank { null },
			userIds = listOfNotNull(userId ?: personId ?: id),
			tags = tags.orEmpty().filter { it.isNotBlank() },
		)
	}

	override suspend fun getDraft(id: String): DraftMessage? {
		return messagesApiFactory.create().getMessageDraft(id).body()
	}

	override suspend fun saveDraft(request: DraftMessageBody, attachments: List<MessageAttachmentFile>): DraftMessage? {
		val response = messagesApiFactory.create().saveDraftWithAttachments(encodeDraftRequest(request), attachments)
		reload(messagesDraftsSource, Unit)
		return runCatching { response.body() }.getOrNull()
	}

	override suspend fun updateDraft(id: String, request: DraftMessageBody, attachments: List<MessageAttachmentFile>): DraftMessage? {
		val response = messagesApiFactory.create().editDraftWithAttachments(id, encodeDraftRequest(request), attachments)
		reload(messagesDraftsSource, Unit)
		return runCatching { response.body() }.getOrNull()
	}

	private fun encodeDraftRequest(request: DraftMessageBody): String =
		json.encodeToString(DraftMessageBody.serializer(), request)
}
