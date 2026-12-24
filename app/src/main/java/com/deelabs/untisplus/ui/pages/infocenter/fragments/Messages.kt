package com.deelabs.untisplus.ui.pages.infocenter.fragments

import android.net.Uri
import android.provider.OpenableColumns
import android.widget.TextView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.DialogProperties
import androidx.core.text.HtmlCompat
import org.koin.androidx.compose.koinViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import com.deelabs.untisplus.R
import com.deelabs.untisplus.api.model.untis.Attachment
import com.deelabs.untisplus.api.model.untis.MessageOfDay
import com.deelabs.untisplus.model.rest.DraftMessage
import com.deelabs.untisplus.model.rest.Message
import com.deelabs.untisplus.model.rest.MessageAttachment
import com.deelabs.untisplus.data.repository.MessageRecipientFilter
import com.deelabs.untisplus.data.repository.MessageRecipientFilterItem
import com.deelabs.untisplus.data.repository.MessageRecipientItem
import com.deelabs.untisplus.data.repository.MessageRecipientOptions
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
	val messageActionError by viewModel.messageActionError.collectAsStateWithLifecycle()
	val composeVisible by viewModel.composeVisible.collectAsStateWithLifecycle()
	val composeDraft by viewModel.composeDraft.collectAsStateWithLifecycle()
	val recipientOptions by viewModel.recipientOptions.collectAsStateWithLifecycle()
	val recipientOption by viewModel.recipientOption.collectAsStateWithLifecycle()
	val recipientItems by viewModel.recipientItems.collectAsStateWithLifecycle()
	val recipientFilters by viewModel.recipientFilters.collectAsStateWithLifecycle()
	val selectedRecipientFilters by viewModel.selectedRecipientFilters.collectAsStateWithLifecycle()
	val messagePermissions by viewModel.messagePermissions.collectAsStateWithLifecycle()
	val folders = buildList {
		add(0 to "Inbox")
		if (messagePermissions.showSentTab) add(1 to "Sent")
		if (messagePermissions.showDraftsTab) add(2 to "Drafts")
	}

	var attachmentsDialog by remember { mutableStateOf<List<Attachment>?>(null) }
	var messageAttachmentsDialog by remember { mutableStateOf<List<MessageAttachment>?>(null) }
	var actionDialog by remember { mutableStateOf<MessageActionDialog?>(null) }
	var selectedFolder by rememberSaveable { mutableStateOf(0) } // 0 inbox,1 sent,2 drafts
	LaunchedEffect(folders) {
		if (selectedFolder !in folders.map { it.first }) selectedFolder = 0
	}

	Box(modifier = Modifier.fillMaxSize()) {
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
								folders.forEach { (index, label) ->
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

						if (selectedFolder == 2) {
							state.drafts.fold(
								onSuccess = { drafts ->
									if (drafts.isEmpty()) {
										item {
											Text(
												text = stringResource(R.string.infocenter_messages_empty),
												textAlign = TextAlign.Center,
												modifier = Modifier.fillMaxWidth().padding(24.dp)
											)
										}
									}
									items(drafts, key = { it.id }) { draft ->
										Card(
											modifier = Modifier
												.padding(horizontal = 16.dp, vertical = 8.dp)
												.clip(CardDefaults.shape),
											onClick = { viewModel.onDraftClick(draft) }
										) {
											MessagePreview(
												subject = draft.subject.orEmpty(),
												body = listOfNotNull(
													draft.contentPreview?.takeIf { it.isNotBlank() },
													draft.content?.takeIf { it.isNotBlank() }
												).firstOrNull().orEmpty(),
												sender = null,
												imageUrl = null,
												time = draft.sentDateTime?.toJavaLocalDateTime(),
												read = true,
												attachments = null
											)
										}
									}
								},
								onFailure = { throwable -> item { InfoCenterError(throwable) } }
							)
						} else {
							val folderMessages = when (selectedFolder) {
								1 -> state.sent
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
			}

			MessageDetails(
				message = selectedMessage,
				messageDetails = selectedMessageDetails,
				messageContent = selectedMessageContent,
				canReply = selectedMessage?.isReplyAllowed == true || selectedMessageDetails?.isReplyAllowed == true,
				canDelete = selectedMessage?.allowMessageDeletion == true || selectedMessageDetails?.allowMessageDeletion == true,
				canConfirmRead = (selectedMessageDetails ?: selectedMessage)?.requestConfirmation?.allowSendRequestConfirmation == true,
				canRevoke = selectedFolder == 1 && (selectedMessageDetails ?: selectedMessage)?.isRevoked != true,
				onReply = { actionDialog = MessageActionDialog.Reply },
				onDelete = { actionDialog = MessageActionDialog.Delete },
				onConfirmRead = { actionDialog = MessageActionDialog.ConfirmRead },
				onRevoke = { actionDialog = MessageActionDialog.Revoke },
				onShowMessageAttachments = { messageAttachmentsDialog = it },
			)

			BackHandler(selectedMessage != null) {
				viewModel.onMessageDismiss()
			}
		}
	}

		if (selectedMessage == null && !composeVisible) {
			FloatingActionButton(
				onClick = viewModel::onComposeClick,
				modifier = Modifier
					.align(Alignment.BottomEnd)
					.padding(16.dp)
			) {
				Text(text = "+")
			}
		}
	}

	attachmentsDialog?.let { attachments ->
		AttachmentsDialog(attachments = attachments, onDismiss = { attachmentsDialog = null })
	}

	messageAttachmentsDialog?.let { attachments ->
		MessageAttachmentsDialog(attachments = attachments, onDismiss = { messageAttachmentsDialog = null })
	}

	val dismissActionDialog = { actionDialog = null }
	when (actionDialog) {
		MessageActionDialog.Reply -> ReplyMessageDialog(
			initialSubject = "Re: " + (selectedMessage?.subject?.htmlToPlainText().orEmpty()),
			onDismiss = dismissActionDialog,
			onSend = { subject, content ->
				actionDialog = null
				viewModel.onMessageReply(subject, content)
			}
		)
		MessageActionDialog.Delete -> MessageConfirmDialog(
			title = R.string.infocenter_messages_delete_title,
			message = R.string.infocenter_messages_delete_message,
			confirmLabel = R.string.infocenter_messages_delete,
			onDismiss = dismissActionDialog,
			onConfirm = {
				actionDialog = null
				viewModel.onMessageDelete()
			}
		)
		MessageActionDialog.ConfirmRead -> MessageConfirmDialog(
			title = R.string.infocenter_messages_confirm_read_title,
			message = R.string.infocenter_messages_confirm_read_message,
			confirmLabel = R.string.infocenter_messages_confirm_read,
			onDismiss = dismissActionDialog,
			onConfirm = {
				actionDialog = null
				viewModel.onMessageConfirmRead()
			}
		)
		MessageActionDialog.Revoke -> MessageConfirmDialog(
			title = R.string.infocenter_messages_revoke_title,
			message = R.string.infocenter_messages_revoke_message,
			confirmLabel = R.string.infocenter_messages_revoke,
			onDismiss = dismissActionDialog,
			onConfirm = {
				actionDialog = null
				viewModel.onMessageRevoke()
			}
		)
		null -> Unit
	}

	if (composeVisible) {
		ComposeMessageDialog(
			recipientOptions = recipientOptions,
			selectedOption = recipientOption,
			recipientItems = recipientItems,
			recipientFilters = recipientFilters,
			selectedRecipientFilters = selectedRecipientFilters,
			permissions = messagePermissions,
			onOptionSelected = viewModel::onRecipientOptionSelected,
			onRecipientSearch = viewModel::onRecipientSearch,
			onRecipientFilterSelected = viewModel::onRecipientFilterSelected,
			initialDraft = composeDraft,
			onDismiss = viewModel::onComposeDismiss,
			onSend = { subject, content, recipientIds, forbidReply, requestReadConfirmation, attachments, option, groupIds, copyToStudent ->
				viewModel.onSendMessage(
					subject = subject,
					content = content,
					recipientIds = recipientIds,
					forbidReply = forbidReply,
					requestReadConfirmation = requestReadConfirmation,
					attachments = attachments,
					recipientOption = option,
					recipientGroupIds = groupIds,
					copyToStudent = copyToStudent,
				)
			},
			onSaveDraft = { subject, content, recipientIds, forbidReply, requestReadConfirmation, attachments, option, groupIds, copyToStudent ->
				viewModel.onSaveDraft(
					subject = subject,
					content = content,
					recipientIds = recipientIds,
					forbidReply = forbidReply,
					requestReadConfirmation = requestReadConfirmation,
					attachments = attachments,
					recipientOption = option,
					recipientGroupIds = groupIds,
					copyToStudent = copyToStudent,
				)
			}
		)
	}

	messageActionError?.let { error ->
		AlertDialog(
			onDismissRequest = viewModel::onMessageActionErrorDismiss,
			title = { Text(stringResource(R.string.infocenter_messages_action_failed)) },
			text = { Text(error) },
			confirmButton = {
				TextButton(onClick = viewModel::onMessageActionErrorDismiss) {
					Text(stringResource(R.string.all_ok))
				}
			}
		)
	}
}

private sealed interface MessageActionDialog {
	data object Reply : MessageActionDialog
	data object Delete : MessageActionDialog
	data object ConfirmRead : MessageActionDialog
	data object Revoke : MessageActionDialog
}

@Composable
private fun ComposeMessageDialog(
	recipientOptions: List<String>,
	selectedOption: String,
	recipientItems: List<MessageRecipientItem>,
	recipientFilters: List<MessageRecipientFilter>,
	selectedRecipientFilters: Map<String, MessageRecipientFilterItem>,
	permissions: com.deelabs.untisplus.data.repository.MessagePermissions,
	onOptionSelected: (String) -> Unit,
	onRecipientSearch: (String) -> Unit,
	onRecipientFilterSelected: (String, MessageRecipientFilterItem?) -> Unit,
	initialDraft: DraftMessage?,
	onDismiss: () -> Unit,
	onSend: (String, String, List<Long>, Boolean, Boolean, List<com.deelabs.untisplus.data.repository.MessageAttachmentFile>, String, List<String>, Boolean?) -> Unit,
	onSaveDraft: (String, String, List<Long>, Boolean, Boolean, List<com.deelabs.untisplus.data.repository.MessageAttachmentFile>, String, List<String>, Boolean?) -> Unit,
) {
	val draftKey = initialDraft?.id
	val context = androidx.compose.ui.platform.LocalContext.current
	var attachments by remember(draftKey) {
		mutableStateOf<List<com.deelabs.untisplus.data.repository.MessageAttachmentFile>>(emptyList())
	}
	val pickFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
		attachments = attachments + uris.mapNotNull { uri -> readAttachment(context, uri) }
			.filter { it.bytes.size <= permissions.maxFileSize }
			.take(permissions.maxFileCount - attachments.size)
	}
	var subject by remember(draftKey) { mutableStateOf(initialDraft?.subject.orEmpty()) }
	var content by remember(draftKey) {
		mutableStateOf(initialDraft?.content ?: initialDraft?.contentPreview.orEmpty())
	}
	val draftRecipientIds = remember(draftKey) {
		(initialDraft?.recipientPersons.orEmpty() + initialDraft?.recipients.orEmpty())
			.mapNotNull { it.userId ?: it.personId ?: it.id }
			.toSet()
	}
	var selectedKeys by remember(draftKey, selectedOption) {
		mutableStateOf(
			recipientItems.filter { it.userIds.any { id -> id in draftRecipientIds } }
				.map { it.key }
				.toSet()
		)
	}
	var forbidReplies by remember(draftKey) { mutableStateOf(initialDraft?.forbidReply == true) }
	var requestReadConfirmation by remember(draftKey) { mutableStateOf(initialDraft?.requestConfirmation == true) }
	var copyToStudents by remember(draftKey) { mutableStateOf(initialDraft?.copyToStudents == true) }
	var recipientSearch by remember(draftKey, selectedOption) { mutableStateOf("") }
	var step by remember(draftKey) { mutableStateOf(if (selectedKeys.isEmpty()) 0 else 1) }
	var showOptionChooser by remember(draftKey) { mutableStateOf(initialDraft == null) }
	var showDiscardDialog by remember(draftKey) { mutableStateOf(false) }
	LaunchedEffect(step, recipientSearch, selectedOption) {
		if (step == 0) {
			kotlinx.coroutines.delay(300)
			onRecipientSearch(recipientSearch)
		}
	}

	val selectedItems = remember(selectedKeys, recipientItems) {
		recipientItems.filter { it.key in selectedKeys }
	}
	val selectedIds = remember(selectedItems) {
		selectedItems.flatMap { it.userIds }.distinct()
	}
	val selectedGroupIds = remember(selectedItems) {
		selectedItems.mapNotNull { it.groupId }
	}

	val selectedSummary = remember(selectedItems) {
		selectedItems.joinToString(", ") { it.displayName }
	}

	val recipientRows = remember(recipientItems) {
		buildList<Pair<String?, MessageRecipientItem?>> {
			var currentSection: String? = null
			recipientItems.forEach { item ->
				if (item.sectionType != currentSection) {
					currentSection = item.sectionType
					add(currentSection to null)
				}
				add(currentSection to item)
			}
		}
	}

	fun requestDismiss() {
		val hasUnsentContent = subject.isNotBlank() || content.isNotBlank() ||
			selectedIds.isNotEmpty() || attachments.isNotEmpty()
		if (hasUnsentContent) showDiscardDialog = true else onDismiss()
	}

	androidx.compose.ui.window.Dialog(
		onDismissRequest = { requestDismiss() },
		properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
	) {
		Surface(
			modifier = Modifier.fillMaxSize(),
			color = MaterialTheme.colorScheme.surface
		) {
			Box(modifier = Modifier.fillMaxSize()) {
			Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
				Row(
					modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
					verticalAlignment = Alignment.CenterVertically
				) {
					IconButton(onClick = { if (step == 1) step = 0 else requestDismiss() }) {
						if (step == 1)
							Text("←", style = MaterialTheme.typography.titleLarge)
						else
							Icon(
								imageVector = Icons.Outlined.Close,
								contentDescription = stringResource(R.string.all_close)
							)
					}
					Column(modifier = Modifier.weight(1f)) {
						Text(
							text = stringResource(
								if (step == 0) R.string.infocenter_messages_who_receive
								else R.string.infocenter_messages_new
							),
							style = MaterialTheme.typography.titleLarge
						)
						if (step == 0 && recipientOptions.size > 1) {
							Text(
								text = MessageRecipientOptions.label(selectedOption),
								style = MaterialTheme.typography.labelMedium,
								color = MaterialTheme.colorScheme.onSurfaceVariant
							)
						}
					}
					if (step == 0) {
						if (recipientOptions.size > 1) {
							TextButton(onClick = { showOptionChooser = true }) {
								Text(stringResource(R.string.infocenter_messages_change))
							}
						} else {
							TextButton(onClick = { showOptionChooser = false }) {
								Text(stringResource(R.string.all_cancel))
							}
						}
					}
				}
				HorizontalDivider()

				if (step == 0) {
					Column(
						modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
						verticalArrangement = Arrangement.spacedBy(8.dp)
					) {
						OutlinedTextField(
							value = recipientSearch,
							onValueChange = { recipientSearch = it },
							label = { Text(stringResource(R.string.infocenter_messages_search_recipients)) },
							singleLine = true,
							modifier = Modifier.fillMaxWidth()
						)
						if (recipientFilters.isNotEmpty()) {
							var activeFilterType by remember(selectedOption) { mutableStateOf<String?>(null) }
							val activeItems = recipientFilters.firstOrNull { it.type == activeFilterType }?.items.orEmpty()
							Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
								Row(
									modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
									horizontalArrangement = Arrangement.spacedBy(8.dp)
								) {
									recipientFilters.forEach { filter ->
										FilterChip(
											selected = filter.type == activeFilterType,
											onClick = {
												activeFilterType = if (activeFilterType == filter.type) null else filter.type
												onRecipientFilterSelected(filter.type, null)
											},
											label = { Text(MessageRecipientOptions.FilterTypes.label(filter.type, filter.subFilterName)) }
										)
									}
								}
								if (activeItems.isNotEmpty()) {
									Row(
										modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
										horizontalArrangement = Arrangement.spacedBy(8.dp)
									) {
										FilterChip(
											selected = activeFilterType != null && selectedRecipientFilters[activeFilterType] == null,
											onClick = { activeFilterType?.let { onRecipientFilterSelected(it, null) } },
											label = { Text(stringResource(R.string.all_all)) }
										)
										activeItems.forEach { item ->
											FilterChip(
												selected = selectedRecipientFilters[activeFilterType]?.referenceId == item.referenceId,
												onClick = { activeFilterType?.let { onRecipientFilterSelected(it, item) } },
												label = { Text(item.name) }
											)
										}
									}
								}
							}
						}
					}
					Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
						if (recipientRows.isEmpty()) {
							Text(
								text = stringResource(R.string.infocenter_messages_no_recipients),
								style = MaterialTheme.typography.bodyMedium,
								color = MaterialTheme.colorScheme.onSurfaceVariant,
								modifier = Modifier.padding(16.dp)
							)
						} else {
							LazyColumn(
								modifier = Modifier.fillMaxSize(),
								contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
							) {
								items(recipientRows, key = { (section, item) -> item?.key ?: "section:$section" }) { (section, item) ->
									if (item == null) {
										Text(
											text = MessageRecipientOptions.SectionTypes.label(section.orEmpty()),
											style = MaterialTheme.typography.labelLarge,
											color = MaterialTheme.colorScheme.primary,
											modifier = Modifier.padding(top = 12.dp, bottom = 4.dp, start = 8.dp)
										)
									} else {
										Row(
											modifier = Modifier
												.fillMaxWidth()
												.clickable {
													selectedKeys = if (item.key in selectedKeys) selectedKeys - item.key else selectedKeys + item.key
												}
												.padding(vertical = 8.dp, horizontal = 8.dp),
											verticalAlignment = Alignment.CenterVertically
										) {
											Checkbox(
												checked = item.key in selectedKeys,
												onCheckedChange = null
											)
											Column(modifier = Modifier.padding(start = 8.dp)) {
												Text(
													text = highlightSearchMatches(item.displayName, recipientSearch.trim()),
													style = MaterialTheme.typography.bodyLarge
												)
												val details = listOfNotNull(
													item.subtitle?.takeIf { it.isNotBlank() },
													item.tags.joinToString(", ").ifBlank { null }
												).joinToString(" · ")
												if (details.isNotBlank()) {
													Text(
														text = highlightSearchMatches(details, recipientSearch.trim()),
														style = MaterialTheme.typography.bodySmall,
														color = MaterialTheme.colorScheme.onSurfaceVariant
													)
												}
											}
										}
									}
								}
							}
						}
					}
					HorizontalDivider()
					Row(
						modifier = Modifier.fillMaxWidth().padding(16.dp),
						verticalAlignment = Alignment.CenterVertically,
						horizontalArrangement = Arrangement.SpaceBetween
					) {
						Text(
							text = stringResource(R.string.infocenter_messages_select_teachers, selectedKeys.size),
							style = MaterialTheme.typography.bodyMedium
						)
						FilledTonalButton(
							onClick = { step = 1 },
							enabled = selectedIds.isNotEmpty()
						) {
							Text(stringResource(R.string.infocenter_messages_continue))
						}
					}
				} else {
					Column(
						modifier = Modifier
							.weight(1f)
							.fillMaxWidth()
							.verticalScroll(rememberScrollState())
							.padding(horizontal = 16.dp, vertical = 12.dp),
						verticalArrangement = Arrangement.spacedBy(12.dp)
					) {
						Row(
							modifier = Modifier.fillMaxWidth().clickable { step = 0 }.padding(vertical = 4.dp),
							verticalAlignment = Alignment.CenterVertically
						) {
							Column(modifier = Modifier.weight(1f)) {
								Text(
									text = stringResource(R.string.infocenter_messages_to),
									style = MaterialTheme.typography.labelMedium,
									color = MaterialTheme.colorScheme.onSurfaceVariant
								)
								Text(
									text = selectedSummary.ifBlank { stringResource(R.string.infocenter_messages_selected_teachers_none) },
									style = MaterialTheme.typography.bodyMedium,
									maxLines = 3,
									overflow = TextOverflow.Ellipsis
								)
							}
							TextButton(onClick = { step = 0 }) {
								Text(stringResource(R.string.infocenter_messages_change))
							}
						}
						HorizontalDivider()
						OutlinedTextField(
							value = subject,
							onValueChange = { subject = it },
							label = { Text(stringResource(R.string.infocenter_messages_reply_subject)) },
							singleLine = true,
							modifier = Modifier.fillMaxWidth()
						)
						OutlinedTextField(
							value = content,
							onValueChange = { content = it },
							label = { Text(stringResource(R.string.infocenter_messages_reply_message)) },
							minLines = 6,
							modifier = Modifier.fillMaxWidth()
						)
						if (selectedOption == MessageRecipientOptions.PARENTS) {
							Row(verticalAlignment = Alignment.CenterVertically) {
								Checkbox(
									checked = copyToStudents,
									onCheckedChange = { copyToStudents = it }
								)
								Text(stringResource(R.string.infocenter_messages_copy_to_students))
							}
						}
						if (permissions.canForbidReplies) {
							Row(verticalAlignment = Alignment.CenterVertically) {
								Checkbox(
									checked = forbidReplies,
									onCheckedChange = { forbidReplies = it }
								)
								Text(stringResource(R.string.infocenter_messages_forbid_replies))
							}
						}
						if (permissions.allowRequestReadConfirmation) {
							Row(verticalAlignment = Alignment.CenterVertically) {
								Checkbox(
									checked = requestReadConfirmation,
									onCheckedChange = { requestReadConfirmation = it }
								)
								Text(stringResource(R.string.infocenter_messages_request_read_confirmation))
							}
						}
						TextButton(
							onClick = { pickFiles.launch(arrayOf("*/*")) },
							enabled = attachments.size < permissions.maxFileCount
						) {
							Text(stringResource(R.string.infocenter_messages_attach_files))
						}
						attachments.forEachIndexed { index, file ->
							Row(
								modifier = Modifier.fillMaxWidth(),
								verticalAlignment = Alignment.CenterVertically
							) {
								Text(file.fileName, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
								IconButton(onClick = { attachments = attachments.filterIndexed { i, _ -> i != index } }) {
									Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.all_delete))
								}
							}
						}
					}
					HorizontalDivider()
					Row(
						modifier = Modifier.fillMaxWidth().padding(16.dp),
						horizontalArrangement = Arrangement.spacedBy(8.dp),
						verticalAlignment = Alignment.CenterVertically
					) {
						OutlinedButton(
							onClick = {
								onSaveDraft(
									subject.trim(),
									content.trim(),
									selectedIds,
									forbidReplies,
									requestReadConfirmation,
									attachments,
									selectedOption,
									selectedGroupIds,
									if (selectedOption == MessageRecipientOptions.PARENTS) copyToStudents else null,
								)
							},
							enabled = subject.isNotBlank() || content.isNotBlank() || selectedIds.isNotEmpty()
						) {
							Text(stringResource(R.string.infocenter_messages_save_draft))
						}
						FilledTonalButton(
							onClick = {
								onSend(
									subject.trim(),
									content.trim(),
									selectedIds,
									forbidReplies,
									requestReadConfirmation,
									attachments,
									selectedOption,
									selectedGroupIds,
									if (selectedOption == MessageRecipientOptions.PARENTS) copyToStudents else null,
								)
							},
							enabled = subject.isNotBlank() && content.isNotBlank() && selectedIds.isNotEmpty(),
							modifier = Modifier.weight(1f)
						) {
							Text(stringResource(R.string.infocenter_messages_send))
						}
					}
				}
			}
			}
			if (showOptionChooser) {
				Box(
					modifier = Modifier
						.fillMaxSize()
						.background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))
						.clickable(enabled = false) {},
					contentAlignment = Alignment.BottomCenter
				) {
					Surface(
						shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
						tonalElevation = 3.dp,
						modifier = Modifier.fillMaxWidth()
					) {
						Column(
							modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 20.dp),
							verticalArrangement = Arrangement.spacedBy(4.dp)
						) {
							Text(
								text = stringResource(R.string.infocenter_messages_who_receive),
								style = MaterialTheme.typography.titleLarge,
								modifier = Modifier.padding(bottom = 8.dp)
							)
							recipientOptions.forEach { option ->
								Row(
									modifier = Modifier
										.fillMaxWidth()
										.clickable {
											onOptionSelected(option)
											showOptionChooser = false
										}
										.padding(vertical = 14.dp),
									verticalAlignment = Alignment.CenterVertically
								) {
									Text(
										text = MessageRecipientOptions.label(option),
										style = MaterialTheme.typography.bodyLarge,
										modifier = Modifier.weight(1f)
									)
								}
								HorizontalDivider()
							}
							TextButton(onClick = { requestDismiss() }, modifier = Modifier.align(Alignment.End)) {
								Text(stringResource(R.string.all_cancel))
							}
						}
					}
				}
			}
		}
	}

	if (showDiscardDialog) {
		AlertDialog(
			onDismissRequest = { showDiscardDialog = false },
			title = { Text(stringResource(R.string.infocenter_messages_discard_title)) },
			text = { Text(stringResource(R.string.infocenter_messages_discard_message)) },
			confirmButton = {
				TextButton(
					onClick = {
						showDiscardDialog = false
						onSaveDraft(
							subject.trim(),
							content.trim(),
							selectedIds,
							forbidReplies,
							requestReadConfirmation,
							attachments,
							selectedOption,
							selectedGroupIds,
							if (selectedOption == MessageRecipientOptions.PARENTS) copyToStudents else null,
						)
					}
				) {
					Text(stringResource(R.string.infocenter_messages_save_draft))
				}
			},
			dismissButton = {
				Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
					TextButton(onClick = { showDiscardDialog = false }) {
						Text(stringResource(R.string.all_cancel))
					}
					TextButton(
						onClick = {
							showDiscardDialog = false
							onDismiss()
						}
					) {
						Text(stringResource(R.string.infocenter_messages_discard))
					}
				}
			}
		)
	}
}

@Composable
private fun ReplyMessageDialog(
	initialSubject: String,
	onDismiss: () -> Unit,
	onSend: (String, String) -> Unit,
) {
	var subject by remember(initialSubject) { mutableStateOf(initialSubject) }
	var content by remember { mutableStateOf("") }

	AlertDialog(
		onDismissRequest = onDismiss,
		title = { Text(stringResource(R.string.infocenter_messages_reply)) },
		text = {
			Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
				OutlinedTextField(
					value = subject,
					onValueChange = { subject = it },
					label = { Text(stringResource(R.string.infocenter_messages_reply_subject)) },
					singleLine = true,
					modifier = Modifier.fillMaxWidth()
				)
				OutlinedTextField(
					value = content,
					onValueChange = { content = it },
					label = { Text(stringResource(R.string.infocenter_messages_reply_message)) },
					minLines = 4,
					modifier = Modifier.fillMaxWidth()
				)
			}
		},
		confirmButton = {
			TextButton(
				onClick = { onSend(subject, content) },
				enabled = content.isNotBlank()
			) {
				Text(stringResource(R.string.infocenter_messages_send))
			}
		},
		dismissButton = {
			TextButton(onClick = onDismiss) {
				Text(stringResource(R.string.all_cancel))
			}
		}
	)
}

@Composable
private fun MessageConfirmDialog(
	title: Int,
	message: Int,
	confirmLabel: Int,
	onDismiss: () -> Unit,
	onConfirm: () -> Unit,
) {
	AlertDialog(
		onDismissRequest = onDismiss,
		title = { Text(stringResource(title)) },
		text = { Text(stringResource(message)) },
		confirmButton = {
			TextButton(onClick = onConfirm) {
				Text(stringResource(confirmLabel))
			}
		},
		dismissButton = {
			TextButton(onClick = onDismiss) {
				Text(stringResource(R.string.all_cancel))
			}
		}
	)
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
	canConfirmRead: Boolean = false,
	canRevoke: Boolean = false,
	onReply: () -> Unit,
	onDelete: () -> Unit,
	onConfirmRead: () -> Unit,
	onRevoke: () -> Unit,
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

							if (showReply || showDelete || canConfirmRead || canRevoke) {
								Column(
									modifier = Modifier
										.fillMaxWidth()
										.padding(horizontal = 16.dp, vertical = 12.dp),
									verticalArrangement = Arrangement.spacedBy(8.dp)
								) {
									if (showReply || showDelete) {
										Row(
											modifier = Modifier.fillMaxWidth(),
											horizontalArrangement = Arrangement.spacedBy(12.dp)
										) {
											if (showReply) {
												FilledTonalButton(
													modifier = Modifier.weight(1f),
													onClick = onReply
												) {
													Text(text = stringResource(R.string.infocenter_messages_reply))
												}
											}
											if (showDelete) {
												FilledTonalButton(
													modifier = Modifier.weight(1f),
													onClick = onDelete
												) {
													Text(text = stringResource(R.string.infocenter_messages_delete))
												}
											}
										}
									}
									if (canConfirmRead || canRevoke) {
										Row(
											modifier = Modifier.fillMaxWidth(),
											horizontalArrangement = Arrangement.spacedBy(12.dp)
										) {
											if (canConfirmRead) {
												FilledTonalButton(
													modifier = Modifier.weight(1f),
													onClick = onConfirmRead
												) {
													Text(text = stringResource(R.string.infocenter_messages_confirm_read))
												}
											}
											if (canRevoke) {
												FilledTonalButton(
													modifier = Modifier.weight(1f),
													onClick = onRevoke
												) {
													Text(text = stringResource(R.string.infocenter_messages_revoke))
												}
											}
										}
									}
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
		val drafts: Result<List<DraftMessage>> = Result.success(emptyList()),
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

private fun readAttachment(
	context: android.content.Context,
	uri: Uri,
): com.deelabs.untisplus.data.repository.MessageAttachmentFile? = runCatching {
	val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
		?.use { cursor ->
			if (cursor.moveToFirst()) cursor.getString(0) else null
		} ?: uri.lastPathSegment ?: "attachment"
	val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
	val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
	com.deelabs.untisplus.data.repository.MessageAttachmentFile(name, mime, bytes)
}.getOrNull()

/** Bolds every case-insensitive occurrence of the applied search text (same as Absences manager). */
private fun highlightSearchMatches(text: String, query: String): AnnotatedString {
	if (query.isBlank()) return AnnotatedString(text)
	return buildAnnotatedString {
		var index = 0
		while (index < text.length) {
			val found = text.indexOf(query, index, ignoreCase = true)
			if (found < 0) {
				append(text, index, text.length)
				break
			}
			append(text, index, found)
			withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
				append(text, found, found + query.length)
			}
			index = found + query.length
		}
	}
}

private fun String.htmlToPlainText(): String =
	HtmlCompat.fromHtml(this, HtmlCompat.FROM_HTML_MODE_COMPACT)
		.toString()
		.replace(Regex("\\s+"), " ")
		.trim()
