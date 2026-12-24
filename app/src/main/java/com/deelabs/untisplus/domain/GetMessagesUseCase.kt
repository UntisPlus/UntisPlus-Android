package com.deelabs.untisplus.domain

import com.deelabs.untisplus.data.repository.MessageRecipientFilter
import com.deelabs.untisplus.data.repository.MessageRecipientItem
import com.deelabs.untisplus.data.repository.MessagePermissions
import com.deelabs.untisplus.data.repository.MessageRecipientOptions
import com.deelabs.untisplus.data.repository.MessagesRepository
import com.deelabs.untisplus.data.repository.UserRepository
import com.deelabs.untisplus.model.rest.DraftMessage
import com.deelabs.untisplus.model.rest.DraftMessageBody
import com.deelabs.untisplus.model.rest.Message
import com.deelabs.untisplus.model.rest.MessageReplyRequest
import com.deelabs.untisplus.model.rest.MessageRequestConfirmation
import com.deelabs.untisplus.model.rest.RecipientIdRef
import com.deelabs.untisplus.model.rest.RecipientsPersonGroup
import com.deelabs.untisplus.model.rest.SendMessageRequest
import crocodile8.universal_cache.CachedSource
import crocodile8.universal_cache.FromCache
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.launch

interface GetMessagesUseCase {
	operator fun invoke(): Flow<Result<List<Message>>>

	operator fun invoke(id: Long): Flow<Result<Message>>

	fun sent(): Flow<Result<List<Message>>>

	fun drafts(): Flow<Result<List<DraftMessage>>>

	suspend fun confirmMessageRead(id: Long): MessageRequestConfirmation

	suspend fun deleteMessage(id: Long)

	suspend fun revokeMessage(id: Long)

	suspend fun replyToMessage(id: Long, content: String, subject: String? = null): Message?

	suspend fun getRecipientGroups(): List<RecipientsPersonGroup>

	suspend fun getMessagesPermissions(): MessagePermissions

	suspend fun getRecipientOptions(): List<String>

	suspend fun getRecipients(option: String): List<MessageRecipientItem>

	suspend fun getRecipientFilters(option: String): List<MessageRecipientFilter>

	suspend fun searchRecipients(option: String, searchText: String): List<MessageRecipientItem>

	suspend fun filterAndSearchRecipients(
		option: String,
		filters: List<MessageRecipientFilter>,
		searchText: String,
	): List<MessageRecipientItem>

	suspend fun sendMessage(
		subject: String,
		content: String,
		recipientIds: List<Long>,
		forbidReply: Boolean = false,
		requestReadConfirmation: Boolean = false,
		draftId: String? = null,
		attachments: List<com.deelabs.untisplus.data.repository.MessageAttachmentFile> = emptyList(),
		recipientOption: String = MessageRecipientOptions.CUSTOM,
		recipientGroupIds: List<String> = emptyList(),
		copyToStudent: Boolean? = null,
	): Message?

	suspend fun getDraft(id: String): DraftMessage?

	suspend fun saveDraft(
		subject: String,
		content: String,
		recipientIds: List<Long>,
		forbidReply: Boolean,
		requestReadConfirmation: Boolean,
		draftId: String? = null,
		attachments: List<com.deelabs.untisplus.data.repository.MessageAttachmentFile> = emptyList(),
		recipientOption: String = MessageRecipientOptions.CUSTOM,
		recipientGroupIds: List<String> = emptyList(),
		copyToStudent: Boolean? = null,
	): DraftMessage?
}

class GetMessagesUseCaseImpl constructor(
	private val userRepository: UserRepository,
	private val messagesRepository: MessagesRepository,
) : GetMessagesUseCase {
	companion object {
		private const val ONE_HOUR: Long = 60 * 60 * 1000
	}

	private val userKey: Long
		get() = userRepository.currentUser!!.id

	/** Emits cached data, a fresh load, and every later refresh triggered by a write. */
	private fun <P : Any, T : Any, R : Any> observe(
		source: CachedSource<P, T>,
		params: P,
		transform: (T) -> R,
	): Flow<Result<R>> = channelFlow {
		val subscribed = CompletableDeferred<Unit>()
		launch {
			source.updates
				.onSubscription { subscribed.complete(Unit) }
				.filter { it.first == params }
				.collect { send(Result.success(transform(it.second.value))) }
		}
		subscribed.await()
		source.get(params, FromCache.CACHED_THEN_LOAD, maxAge = ONE_HOUR, additionalKey = userKey)
			.collect { send(Result.success(transform(it))) }
	}.catch { emit(Result.failure(it)) }

	override operator fun invoke(): Flow<Result<List<Message>>> = observe(
		messagesRepository.messagesSource(), Unit
	) { response ->
		(response.incomingMessages ?: emptyList()) + (response.readConfirmationMessages ?: emptyList())
	}

	override operator fun invoke(id: Long): Flow<Result<Message>> = observe(
		messagesRepository.messageSource(), id
	) { it }

	override fun sent(): Flow<Result<List<Message>>> = observe(
		messagesRepository.messagesSentSource(), Unit
	) { it }

	override fun drafts(): Flow<Result<List<DraftMessage>>> = observe(
		messagesRepository.messagesDraftsSource(), Unit
	) { it }

	override suspend fun confirmMessageRead(id: Long): MessageRequestConfirmation =
		messagesRepository.confirmMessageRead(id)

	override suspend fun deleteMessage(id: Long) = messagesRepository.deleteMessage(id)

	override suspend fun revokeMessage(id: Long) = messagesRepository.revokeMessage(id)

	override suspend fun replyToMessage(id: Long, content: String, subject: String?): Message? =
		messagesRepository.replyToMessage(id, MessageReplyRequest(content = content, subject = subject))

	override suspend fun getRecipientGroups(): List<RecipientsPersonGroup> =
		messagesRepository.getRecipientGroups()

	override suspend fun getMessagesPermissions(): MessagePermissions = messagesRepository.getMessagesPermissions()

	override suspend fun getRecipientOptions(): List<String> = messagesRepository.getRecipientOptions()

	override suspend fun getRecipients(option: String): List<MessageRecipientItem> = messagesRepository.getRecipients(option)

	override suspend fun getRecipientFilters(option: String): List<MessageRecipientFilter> = messagesRepository.getRecipientFilters(option)

	override suspend fun searchRecipients(option: String, searchText: String): List<MessageRecipientItem> =
		messagesRepository.searchRecipients(option, searchText)

	override suspend fun filterAndSearchRecipients(
		option: String,
		filters: List<MessageRecipientFilter>,
		searchText: String,
	): List<MessageRecipientItem> = messagesRepository.filterAndSearchRecipients(option, filters, searchText)

	override suspend fun getDraft(id: String): DraftMessage? = messagesRepository.getDraft(id)

	override suspend fun sendMessage(
		subject: String,
		content: String,
		recipientIds: List<Long>,
		forbidReply: Boolean,
		requestReadConfirmation: Boolean,
		draftId: String?,
		attachments: List<com.deelabs.untisplus.data.repository.MessageAttachmentFile>,
		recipientOption: String,
		recipientGroupIds: List<String>,
		copyToStudent: Boolean?,
	): Message? = messagesRepository.sendMessage(
		SendMessageRequest(
			recipientOption = recipientOption,
			copyToStudent = copyToStudent,
			subject = subject,
			content = content,
			recipientUserIds = recipientIds,
			recipientPersonIds = recipientIds,
			recipientGroupIds = recipientGroupIds,
			requestConfirmation = requestReadConfirmation,
			recipientPersons = recipientIds.map { id ->
				RecipientIdRef(id = id, userId = id, personId = id)
			},
			forbidReply = forbidReply,
			requestReadConfirmation = requestReadConfirmation,
			draftMessageId = draftId,
		),
		attachments = attachments,
	)

	override suspend fun saveDraft(
		subject: String,
		content: String,
		recipientIds: List<Long>,
		forbidReply: Boolean,
		requestReadConfirmation: Boolean,
		draftId: String?,
		attachments: List<com.deelabs.untisplus.data.repository.MessageAttachmentFile>,
		recipientOption: String,
		recipientGroupIds: List<String>,
		copyToStudent: Boolean?,
	): DraftMessage? {
		val body = DraftMessageBody(
			recipientOption = recipientOption,
			copyToStudent = copyToStudent,
			subject = subject,
			content = content,
			recipientUserIds = recipientIds,
			recipientPersonIds = recipientIds,
			recipientGroupIds = recipientGroupIds.ifEmpty { null },
			requestConfirmation = requestReadConfirmation,
			forbidReply = forbidReply,
		)
		return if (draftId == null) {
			messagesRepository.saveDraft(body, attachments)
		} else {
			messagesRepository.updateDraft(draftId, body, attachments)
		}
	}
}
