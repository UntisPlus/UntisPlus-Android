package com.deelabs.untisplus.ui.dialogs

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.deelabs.untisplus.R
import com.deelabs.untisplus.api.model.untis.Attachment
import com.deelabs.untisplus.model.rest.MessageAttachment

private data class AttachmentDialogItem(
	val name: String,
	val url: String?
)

@Composable
fun AttachmentsDialog(
	attachments: List<Attachment>,
	onDismiss: () -> Unit
) {
	AttachmentsDialogContent(
		items = attachments.map { AttachmentDialogItem(name = it.name, url = it.url) },
		onDismiss = onDismiss
	)
}

/**
 * Dialog for messenger (InfoCenter) attachments. Entries without a download URL are shown but cannot be opened.
 */
@Composable
fun MessageAttachmentsDialog(
	attachments: List<MessageAttachment>,
	onDismiss: () -> Unit
) {
	val unnamed = stringResource(id = R.string.infocenter_messages_attachment_unnamed)
	AttachmentsDialogContent(
		items = attachments.map {
			AttachmentDialogItem(
				name = it.name?.takeIf { name -> name.isNotBlank() }
					?: it.fileName?.takeIf { name -> name.isNotBlank() }
					?: unnamed,
				url = it.downloadUrl?.takeIf { url -> url.isNotBlank() }
			)
		},
		onDismiss = onDismiss
	)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AttachmentsDialogContent(
	items: List<AttachmentDialogItem>,
	onDismiss: () -> Unit
) {
	val uriHandler = LocalUriHandler.current

	BasicAlertDialog(onDismissRequest = onDismiss) {
		Surface(
			modifier = Modifier.padding(vertical = 24.dp),
			shape = AlertDialogDefaults.shape,
			color = AlertDialogDefaults.containerColor,
			tonalElevation = AlertDialogDefaults.TonalElevation
		) {
			Column {
				ProvideTextStyle(value = MaterialTheme.typography.headlineSmall) {
					Box(
						Modifier
							.padding(top = 24.dp, bottom = 16.dp)
							.padding(horizontal = 24.dp)
					) {
						Text(text = stringResource(id = R.string.infocenter_messages_attachments))
					}
				}

				LazyColumn(
					modifier = Modifier.fillMaxWidth()
				) {
					items(items) { item ->
						val url = item.url
						ListItem(
							colors = ListItemDefaults.colors(containerColor = Color.Transparent), // No idea why, but ListItem has the wrong background color otherwise
							headlineContent = { Text(item.name) },
							leadingContent = {
								Icon(
									painter = painterResource(id = R.drawable.infocenter_attachment),
									contentDescription = null
								)
							},
							modifier = Modifier
								.clickable(enabled = url != null) {
									url?.let { uriHandler.openUri(it) }
								}
								.padding(horizontal = 8.dp)
						)
					}
				}

				TextButton(
					modifier = Modifier
						.align(Alignment.End)
						.padding(top = 16.dp, bottom = 24.dp)
						.padding(horizontal = 24.dp),
					onClick = onDismiss
				) {
					Text(text = stringResource(id = R.string.all_close))
				}
			}
		}
	}
}
