package com.deelabs.untisplus.domain

import com.deelabs.untisplus.data.repository.MessagesRepository
import com.deelabs.untisplus.data.repository.UserRepository
import com.deelabs.untisplus.model.rest.Message
import crocodile8.universal_cache.FromCache
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

interface GetMessagesUseCase {
	operator fun invoke(): Flow<Result<List<Message>>>

	operator fun invoke(id: Long): Flow<Result<Message>>

	fun sent(): Flow<Result<List<Message>>>

	fun drafts(): Flow<Result<List<Message>>>
}

class GetMessagesUseCaseImpl constructor(
	private val userRepository: UserRepository,
	private val messagesRepository: MessagesRepository,
) : GetMessagesUseCase {
	companion object {
		private const val ONE_HOUR: Long = 60 * 60 * 1000
	}

	override operator fun invoke(): Flow<Result<List<Message>>> = messagesRepository.messagesSource()
		.get(Unit, FromCache.CACHED_THEN_LOAD, maxAge = ONE_HOUR, additionalKey = userRepository.currentUser!!.id)
		.map { (it.incomingMessages ?: emptyList()) + (it.readConfirmationMessages ?: emptyList()) }
		.map(Result.Companion::success)
		.catch { emit(Result.failure(it)) }

	override operator fun invoke(id: Long): Flow<Result<Message>> = messagesRepository.messageSource()
		.get(id, FromCache.IF_HAVE, maxAge = ONE_HOUR, additionalKey = userRepository.currentUser!!.id)
		.map(Result.Companion::success)
		.catch { emit(Result.failure(it)) }

	override fun sent(): Flow<Result<List<Message>>> = messagesRepository.messagesSentSource()
		.get(Unit, FromCache.CACHED_THEN_LOAD, maxAge = ONE_HOUR, additionalKey = userRepository.currentUser!!.id)
		.map(Result.Companion::success)
		.catch { emit(Result.failure(it)) }

	override fun drafts(): Flow<Result<List<Message>>> = messagesRepository.messagesDraftsSource()
		.get(Unit, FromCache.CACHED_THEN_LOAD, maxAge = ONE_HOUR, additionalKey = userRepository.currentUser!!.id)
		.map(Result.Companion::success)
		.catch { emit(Result.failure(it)) }
}
