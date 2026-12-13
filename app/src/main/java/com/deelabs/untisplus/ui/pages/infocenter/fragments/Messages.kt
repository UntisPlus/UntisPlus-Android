package com.deelabs.untisplus.ui.pages.infocenter.fragments

import android.widget.TextView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.text.HtmlCompat
import org.koin.androidx.compose.koinViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import com.deelabs.untisplus.R
import com.deelabs.untisplus.api.model.untis.Attachment
import com.deelabs.untisplus.api.model.untis.MessageOfDay
import com.deelabs.untisplus.model.rest.Message
import com.deelabs.untisplus.model.rest.MessageAttachment
import com.deelabs.untisplus.ui.dialogs.AttachmentsDialog
import com.deelabs.untisplus.ui.dialogs.MessageAttachmentsDialog
import com.deelabs.untisplus.ui.pages.infocenter.InfoCenterViewModel
import io.github.fornewid.placeholder.foundation.PlaceholderDefaults
import io.github.fornewid.placeholder.foundation.PlaceholderHighlight
import io.github.fornewid.placeholder.foundation.placeholder
import io.github.fornewid.placeholder.foundation.shimmer
import io.github.fornewid.placeholder.material3.color
import io.github.fornewid.placeholder.material3.shimmerHighlightColor
import kotlinx.datetime.toJavaLocalDateTime
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun InfoCenterMessages(viewModel: InfoCenterViewModel = koinViewModel()) {
	val uiState by viewModel.messagesState.collectAsStateWithLifecycle()
	val selectedMessage by viewModel.selectedMessage.collectAsStateWithLifecycle()
	val selectedMessageDetails by viewModel.selectedMessageDetails.collectAsStateWithLifecycle()
	val selectedMessageContent by viewModel.selectedMessageContent.collectAsStateWithLifecycle()

	var attachmentsDialog by remember { mutableStateOf<List<Attachment>?>(null) }
	var messageAttachmentsDialog by remember { mutableStateOf<List<MessageAttachment>?>(null) }
	var selectedFolder by rememberSaveable { mutableStateOf(0) } // 0 inbox,1 sent,2 drafts

	Crossfade(targetState = uiState, label = "InfoCenter Messages Content") { state ->
		SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
			LazyColumn(
				horizontalAlignment = Alignment.CenterHorizontally,
				modifier = Modifier.fillMaxSize()
			) {
				when (state) {
					MessagesUiState.Loading -> items(3) { CardLoading() }
					is MessagesUiState.Success -> {
						item {
							Row(
								modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
								horizontalArrangement = Arrangement.spacedBy(8.dp)
							) {
								listOf("Inbox", "Sent", "Drafts").forEachIndexed { index, label ->
									FilledTonalButton(
										onClick = { selectedFolder = index },
										colors = if (selectedFolder == index) ButtonDefaults.filledTonalButtonColors() else ButtonDefaults.filledTonalButtonColors(
											containerColor = MaterialTheme.colorScheme.surfaceVariant,
											contentColor = MaterialTheme.colorScheme.onSurfaceVariant
										)
									) { Text(label) }
								}
							}
						}

						if (selectedFolder == 0) {
							state.messagesOfDay.fold(
								onSuccess = {
									items(it) { message ->
										Card(
											modifier = Modifier
												.padding(horizontal = 16.dp, vertical = 8.dp)
												.clip(CardDefaults.shape)
										) {
											MessagePreview(
												subject = message.subject,
												body = message.body,
												fullBody = true,
												attachments = message.attachments,
												onShowAttachments = { attachmentsDialog = message.attachments },
											)
										}
									}
								},
								onFailure = { item { InfoCenterError(it) } }
							)
						}

						val folderMessages = when (selectedFolder) {
							1 -> state.sent
							2 -> state.drafts
							else -> state.messages
						}
						folderMessages.fold(
							onSuccess = {
								if (it.isEmpty() && (selectedFolder != 0 || state.messagesOfDay.getOrDefault(emptyList()).isEmpty())) {
									item {
										Text(
											text = stringResource(R.string.infocenter_messages_empty),
											textAlign = TextAlign.Center,
											modifier = Modifier.fillMaxWidth().padding(24.dp)
										)
									}
								}
								items(it) { message ->
									AnimatedVisibility(
										visible = message != selectedMessage,
										modifier = Modifier.animateItem()
									) {
										Card(
											modifier = Modifier
												.padding(horizontal = 16.dp, vertical = 8.dp)
												.sharedBounds(
													sharedContentState = rememberSharedContentState(key = "${message.id}-bounds"),
													animatedVisibilityScope = this@AnimatedVisibility,
													clipInOverlayDuringTransition = OverlayClip(CardDefaults.shape)
												)
												.clip(CardDefaults.shape),
											onClick = { viewModel.onMessageClicked(message) }
										) {
											val meta = listOfNotNull(
												message.requestConfirmationStatus?.totalRequestCount?.let { total ->
													stringResource(
														R.string.infocenter_messages_read_confirmation_meta,
														message.requestConfirmationStatus?.confirmedRequestCount ?: 0,
														total
													)
												},
												if (message.hasAttachments == true)
													stringResource(R.string.infocenter_messages_attachments)
												else null
											).joinToString(" · ")
											MessagePreview(
												modifier = Modifier
													.sharedElement(
														sharedContentState = rememberSharedContentState(key = message.id),
														animatedVisibilityScope = this@AnimatedVisibility,
													),
												subject = message.subject ?: "",
												body = listOfNotNull(message.contentPreview?.takeIf { s -> s.isNotBlank() }, meta.takeIf { s -> s.isNotBlank() }).joinToString("\n"),
												sender = message.sender?.displayName,
												imageUrl = message.sender?.imageUrl,
												time = message.sentDateTime?.toJavaLocalDateTime(),
												read = message.isMessageRead ?: true,
												attachments = null
											)
										}
									}
								}
							},
							onFailure = { throwable ->
								if (selectedFolder != 0 || state.messagesOfDay.getOrNull()?.isEmpty() == true) {
									item { InfoCenterError(throwable) }
								}
							}
						)
					}
				}
			}

			MessageDetails(
				message = selectedMessage,
				messageDetails = selectedMessageDetails,
				messageContent = selectedMessageContent,
				canReply = selectedMessage?.isReplyAllowed == true,
				canDelete = selectedMessage?.allowMessageDeletion == true,
				onReply = { viewModel.onMessageReply() },
				onDelete = { viewModel.onMessageDelete() },
				onShowMessageAttachments = { messageAttachmentsDialog = it },
			)

			BackHandler(selectedMessage != null) {
				viewModel.onMessageDismiss()
			}
		}
	}

	attachmentsDialog?.let { attachments ->
		AttachmentsDialog(attachments = attachments, onDismiss = { attachmentsDialog = null })
	}

	messageAttachmentsDialog?.let { attachments ->
		MessageAttachmentsDialog(attachments = attachments, onDismiss = { messageAttachmentsDialog = null })
	}
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun SharedTransitionScope.MessageDetails(
	message: Message?,
	messageDetails: Message?,
	messageContent: String?,
	modifier: Modifier = Modifier,
	canReply: Boolean = false,
	canDelete: Boolean = false,
	onReply: () -> Unit,
	onDelete: () -> Unit,
	onShowMessageAttachments: (List<MessageAttachment>) -> Unit,
) {
	AnimatedContent(
		modifier = modifier.fillMaxSize(),
		targetState = message,
		transitionSpec = {
			fadeIn() togetherWith fadeOut()
		},
		label = "MessageDetails"
	) { targetMessage ->
		Box(
			modifier = Modifier.fillMaxSize()
		) {
			if (targetMessage != null) {
				val details = messageDetails?.takeIf { it.id == targetMessage.id } ?: targetMessage
				val attachments = messageAttachments(targetMessage, details)
				val showReply = canReply || details.isReplyAllowed == true
				val showDelete = canDelete || details.allowMessageDeletion == true ||
					details.requestConfirmation?.allowMessageDeletion == true

				Surface(modifier = Modifier.fillMaxSize()) {
					Column(
						modifier = Modifier
							.fillMaxSize()
							.verticalScroll(rememberScrollState())
					) {
						Card(
							modifier = Modifier
								.padding(horizontal = 16.dp, vertical = 8.dp)
								.sharedBounds(
									sharedContentState = rememberSharedContentState(key = "${targetMessage.id}-bounds"),
									animatedVisibilityScope = this@AnimatedContent,
									clipInOverlayDuringTransition = OverlayClip(CardDefaults.shape)
								)
								.clip(CardDefaults.shape)
						) {
							Column {
								MessagePreview(
									modifier = Modifier
										.sharedElement(
											sharedContentState = rememberSharedContentState(key = targetMessage.id),
											animatedVisibilityScope = this@AnimatedContent,
										),
									subject = targetMessage.subject ?: "",
									sender = targetMessage.sender?.displayName,
									imageUrl = targetMessage.sender?.imageUrl,
									time = targetMessage.sentDateTime?.toJavaLocalDateTime(),
									read = targetMessage.isMessageRead ?: true,
									attachments = null
								)

								HtmlText(
									html = messageContent ?: "",
									color = MaterialTheme.colorScheme.onSurface,
									modifier = Modifier
										.fillMaxWidth()
										.padding(horizontal = 16.dp)
										.placeholder(
											visible = messageContent == null,
											color = PlaceholderDefaults.color(),
											shape = RoundedCornerShape(4.dp),
											highlight = PlaceholderHighlight.shimmer(
												PlaceholderDefaults.shimmerHighlightColor()
											)
										)
								)

								MessageExtraDetails(
									message = details,
									attachments = attachments,
									onShowAttachments = { onShowMessageAttachments(attachments) }
								)

								if (showReply || showDelete) {
									Column(
										modifier = Modifier
											.fillMaxWidth()
											.padding(horizontal = 16.dp, vertical = 12.dp)
									) {
										Row(
											modifier = Modifier.fillMaxWidth(),
											horizontalArrangement = Arrangement.spacedBy(12.dp)
										) {
											if (showReply) {
												FilledTonalButton(
													modifier = Modifier.weight(1f),
													enabled = false,
													onClick = onReply
												) {
													Text(text = stringResource(R.string.infocenter_messages_reply))
												}
											}
											if (showDelete) {
												FilledTonalButton(
													modifier = Modifier.weight(1f),
													enabled = false,
													onClick = onDelete
												) {
													Text(text = stringResource(R.string.infocenter_messages_delete))
												}
											}
										}
										Text(
											text = stringResource(R.string.infocenter_messages_actions_unavailable),
											style = MaterialTheme.typography.labelSmall,
											color = MaterialTheme.colorScheme.onSurfaceVariant,
											modifier = Modifier.padding(top = 6.dp)
										)
									}
								} else {
									Spacer(modifier = Modifier.height(12.dp))
								}
							}
						}
					}
				}
			}
		}
	}
}

@Composable
private fun MessageExtraDetails(
	message: Message,
	attachments: List<MessageAttachment>,
	onShowAttachments: () -> Unit,
	modifier: Modifier = Modifier,
) {
	val status = message.requestConfirmationStatus
	val totalRequestCount = status?.totalRequestCount
	val confirmation = message.requestConfirmation
	val recipients = (message.recipients.orEmpty() + message.recipientGroups.orEmpty() + message.recipientPersons.orEmpty())
		.distinctBy { it.id?.toString() ?: it.displayName ?: it.className }
	val replyHistory = message.replyHistory.orEmpty()
	val recipientCount = message.numberOfRecipients ?: recipients.size
	val hasConfirmationDetails = confirmation != null && (
		!confirmation.confirmerUserDisplayName.isNullOrBlank() ||
			confirmation.confirmationDate != null ||
			confirmation.allowSendRequestConfirmation != null
		)

	if (attachments.isEmpty() && totalRequestCount == null && !hasConfirmationDetails &&
		recipients.isEmpty() && message.numberOfRecipients == null && replyHistory.isEmpty()
	) return

	Column(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
		if (attachments.isNotEmpty()) {
			FilledTonalButton(
				modifier = Modifier.padding(top = 4.dp),
				onClick = onShowAttachments
			) {
				Text(text = stringResource(R.string.infocenter_messages_attachments_count, attachments.size))
			}
		}

		if (totalRequestCount != null) {
			SectionTitle(text = stringResource(R.string.infocenter_messages_read_confirmation))
			Text(
				text = stringResource(
					R.string.infocenter_messages_read_confirmation_status,
					status?.confirmedRequestCount ?: 0,
					totalRequestCount
				),
				style = MaterialTheme.typography.bodySmall,
				color = MaterialTheme.colorScheme.onSurfaceVariant
			)
		}

		if (hasConfirmationDetails) {
			confirmation?.let { confirmation ->
				val confirmedBy = confirmation.confirmerUserDisplayName?.takeIf { it.isNotBlank() }
				val confirmedOn = confirmation.confirmationDate?.toJavaLocalDateTime()?.format(
					DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
				)
				if (confirmedBy != null) {
					Text(
						text = stringResource(R.string.infocenter_messages_confirmation_confirmed_by, confirmedBy),
						style = MaterialTheme.typography.bodySmall,
						color = MaterialTheme.colorScheme.onSurfaceVariant
					)
				}
				if (confirmedOn != null) {
					Text(
						text = stringResource(R.string.infocenter_messages_confirmation_confirmed_on, confirmedOn),
						style = MaterialTheme.typography.bodySmall,
						color = MaterialTheme.colorScheme.onSurfaceVariant
					)
				}
				confirmation.allowSendRequestConfirmation?.let { allowed ->
					Text(
						text = stringResource(
							if (allowed)
								R.string.infocenter_messages_confirmation_request_open
							else
								R.string.infocenter_messages_confirmation_request_closed
						),
						style = MaterialTheme.typography.bodySmall,
						color = MaterialTheme.colorScheme.onSurfaceVariant
					)
				}
			}
		}

		if (recipients.isNotEmpty() || message.numberOfRecipients != null) {
			SectionTitle(text = stringResource(R.string.infocenter_messages_recipients, recipientCount))
			val names = recipients.mapNotNull {
				it.displayName?.takeIf { name -> name.isNotBlank() }
					?: it.className?.takeIf { name -> name.isNotBlank() }
			}.distinct()
			if (names.isNotEmpty()) {
				Text(
					text = names.joinToString(", "),
					style = MaterialTheme.typography.bodySmall,
					color = MaterialTheme.colorScheme.onSurfaceVariant
				)
			}
		}

		if (replyHistory.isNotEmpty()) {
			SectionTitle(text = stringResource(R.string.infocenter_messages_reply_history))
			replyHistory.forEach { reply ->
				ReplyHistoryItem(reply = reply)
			}
		}
	}
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
	Text(
		text = text,
		modifier = modifier.padding(top = 12.dp, bottom = 4.dp),
		style = MaterialTheme.typography.titleSmall,
		color = MaterialTheme.colorScheme.onSurface
	)
}

@Composable
private fun ReplyHistoryItem(reply: Message) {
	Column(
		modifier = Modifier
			.fillMaxWidth()
			.padding(start = 8.dp, top = 6.dp)
	) {
		Row(
			modifier = Modifier.fillMaxWidth(),
			verticalAlignment = Alignment.CenterVertically
		) {
			Text(
				text = reply.sender?.displayName
					?.takeIf { it.isNotBlank() }
					?: stringResource(R.string.infocenter_messages_reply_unknown_sender),
				modifier = Modifier.weight(1f),
				style = MaterialTheme.typography.bodySmall,
				fontWeight = FontWeight.Medium,
				color = MaterialTheme.colorScheme.onSurface
			)
			reply.sentDateTime?.let { sent ->
				Text(
					text = sent.toJavaLocalDateTime().format(
						DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
					),
					style = MaterialTheme.typography.labelSmall,
					color = MaterialTheme.colorScheme.onSurfaceVariant
				)
			}
		}
		val preview = reply.contentPreview?.takeIf { it.isNotBlank() } ?: reply.content
		preview?.let {
			Text(
				text = it.htmlToPlainText(),
				maxLines = 3,
				overflow = TextOverflow.Ellipsis,
				style = MaterialTheme.typography.bodySmall,
				color = MaterialTheme.colorScheme.onSurfaceVariant
			)
		}
	}
}

private fun messageAttachments(message: Message, details: Message): List<MessageAttachment> =
	(
		message.attachments.orEmpty() +
			details.attachments.orEmpty() +
			message.storageAttachments.orEmpty() +
			details.storageAttachments.orEmpty() +
			listOfNotNull(message.blobAttachment, details.blobAttachment)
		)
		.filter { it.downloadable == true || !it.downloadUrl.isNullOrBlank() }
		.distinctBy { it.id ?: "${it.name}|${it.fileName}|${it.downloadUrl}" }

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun SharedTransitionScope.MessagePreview(
	subject: String,
	modifier: Modifier = Modifier,
	body: String? = null,
	fullBody: Boolean = false,
	sender: String? = null,
	imageUrl: String? = null,
	time: LocalDateTime? = null,
	read: Boolean = true,
	attachments: List<Attachment>? = null,
	onShowAttachments: () -> Unit = {}
) {
	val textColor = MaterialTheme.colorScheme.onSurfaceVariant
	val textContent = @Composable {
		Column {
			if (subject.isNotBlank()) {
				Text(
					text = subject.htmlToPlainText(),
					maxLines = 1,
					overflow = TextOverflow.Ellipsis,
					fontWeight = if (!read) FontWeight.Bold else null,
					color = MaterialTheme.colorScheme.onSurface
				)
				body?.let {
					if (fullBody) {
						HtmlText(html = it, color = textColor)
					} else {
						Text(
							text = it.htmlToPlainText(),
							maxLines = 1,
							overflow = TextOverflow.Ellipsis,
							fontWeight = if (!read) FontWeight.Bold else null,
							color = MaterialTheme.colorScheme.onSurfaceVariant
						)
					}
				}
			} else {
				body?.let { HtmlText(html = it, color = textColor) }
			}
		}
	}

	Row(
		modifier = modifier
			.fillMaxWidth()
			.padding(horizontal = 16.dp, vertical = 12.dp),
	) {
		imageUrl?.let {
			val painter = rememberAsyncImagePainter(imageUrl, contentScale = ContentScale.Crop)

			Image(
				painter = painter,
				contentScale = ContentScale.Crop,
				contentDescription = null,
				modifier = Modifier
					.padding(end = 16.dp)
					.size(40.dp)
					.clip(shape = CircleShape)
					.placeholder(
						visible = painter.state !is AsyncImagePainter.State.Success,
						color = PlaceholderDefaults.color(),
						highlight = PlaceholderHighlight.shimmer(PlaceholderDefaults.shimmerHighlightColor())
					)
			)
		}

		Column(
			modifier = Modifier
				.weight(1f)
		) {
			sender?.let {
				Text(
					text = sender,
					maxLines = 1,
					overflow = TextOverflow.Ellipsis,
					style = MaterialTheme.typography.bodyMedium,
					color = MaterialTheme.colorScheme.onSurface
				)
			}
			textContent()
		}

		Column(
			horizontalAlignment = Alignment.End,
			modifier = Modifier
				.padding(start = 16.dp)
		) {
			time?.let {
				Text(
					text = if (time.toLocalDate().equals(LocalDate.now()))
						time.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
					else
						time.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)),
					style = MaterialTheme.typography.bodySmall,
					color = MaterialTheme.colorScheme.onSurfaceVariant
				)
			}
			attachments?.let {
				IconButton(onClick = {
					onShowAttachments()
				}) {
					Icon(
						painter = painterResource(id = R.drawable.infocenter_attachments),
						contentDescription = stringResource(id = R.string.infocenter_messages_attachments)
					)
				}
			}
		}
	}
}

sealed interface MessagesUiState {
	data object Loading : MessagesUiState

	data class Success(
		val messagesOfDay: Result<List<MessageOfDay>>,
		val messages: Result<List<Message>>,
		val sent: Result<List<Message>> = Result.success(emptyList()),
		val drafts: Result<List<Message>> = Result.success(emptyList()),
	) : MessagesUiState {
		val isMessagesEmpty: Boolean
			get() = messagesOfDay.getOrDefault(emptyList()).isEmpty()
				&& messages.getOrDefault(emptyList()).isEmpty()
				&& sent.getOrDefault(emptyList()).isEmpty()
				&& drafts.getOrDefault(emptyList()).isEmpty()
	}
}

@Composable
private fun HtmlText(html: String, color: Color, modifier: Modifier = Modifier) {
	AndroidView(
		modifier = modifier,
		factory = { context ->
			TextView(context).apply {
				setTextColor(color.toArgb())
			}
		},
		update = {
			it.text = HtmlCompat.fromHtml(html, HtmlCompat.FROM_HTML_MODE_COMPACT)
		}
	)
}

private fun String.htmlToPlainText(): String =
	HtmlCompat.fromHtml(this, HtmlCompat.FROM_HTML_MODE_COMPACT)
		.toString()
		.replace(Regex("\\s+"), " ")
		.trim()
