package com.deelabs.untisplus.ui.pages.substitutionrequests

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.deelabs.untisplus.R
import com.deelabs.untisplus.api.model.untis.substitutionplanning.SubstitutionRequestState
import com.deelabs.untisplus.ui.common.AppScaffold
import org.koin.androidx.compose.koinViewModel
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubstitutionRequests(
	onBack: () -> Unit = {},
	viewModel: SubstitutionRequestsViewModel = koinViewModel()
) {
	val state by viewModel.state.collectAsStateWithLifecycle()

	LaunchedEffect(Unit) {
		viewModel.load()
	}

	AppScaffold(
		topBar = {
			CenterAlignedTopAppBar(
				title = { Text(stringResource(R.string.activity_title_substitution_requests)) },
				navigationIcon = {
					IconButton(onClick = onBack) {
						Icon(
							imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
							contentDescription = stringResource(R.string.all_back)
						)
					}
				},
				actions = {
					IconButton(
						onClick = { viewModel.load(refresh = true) },
						enabled = !state.loading && !state.refreshing
					) {
						Icon(
							imageVector = Icons.Outlined.Refresh,
							contentDescription = stringResource(R.string.all_refresh)
						)
					}
				}
			)
		}
	) { innerPadding ->
		Box(
			modifier = Modifier
				.padding(innerPadding)
				.fillMaxSize()
		) {
			when {
				state.loading -> CircularProgressIndicator(
					modifier = Modifier.align(Alignment.Center)
				)

				state.error != null && state.requests.isEmpty() -> CenteredText(
					text = state.error ?: stringResource(R.string.errormessagedictionary_generic)
				)

				state.requests.isEmpty() -> CenteredText(
					text = stringResource(R.string.substitution_requests_empty)
				)

				else -> SubstitutionRequestsContent(
					state = state,
					onAccept = viewModel::accept,
					onDecline = viewModel::decline
				)
			}
		}
	}
}

@Composable
private fun CenteredText(text: String) {
	Box(
		modifier = Modifier
			.fillMaxSize()
			.padding(24.dp),
		contentAlignment = Alignment.Center
	) {
		Text(
			text = text,
			textAlign = TextAlign.Center,
			style = MaterialTheme.typography.bodyLarge
		)
	}
}

@Composable
private fun SubstitutionRequestsContent(
	state: SubstitutionRequestsUiState,
	onAccept: (SubstitutionRequestUi) -> Unit,
	onDecline: (SubstitutionRequestUi) -> Unit,
) {
	var confirmation by remember { mutableStateOf<Confirmation?>(null) }

	LazyColumn(
		modifier = Modifier.fillMaxSize(),
		contentPadding = androidx.compose.foundation.layout.PaddingValues(
			horizontal = 16.dp,
			vertical = 8.dp
		),
		verticalArrangement = Arrangement.spacedBy(8.dp)
	) {
		state.error?.let { message ->
			item(key = "error") {
				Text(
					text = message,
					color = MaterialTheme.colorScheme.error,
					style = MaterialTheme.typography.bodySmall
				)
			}
		}

		items(state.requests, key = { it.id }) { request ->
			SubstitutionRequestCard(
				request = request,
				actionInProgress = state.actionInProgressId == request.id,
				onAccept = { confirmation = Confirmation(request, accept = true) },
				onDecline = { confirmation = Confirmation(request, accept = false) }
			)
		}
	}

	confirmation?.let { pending ->
		AlertDialog(
			onDismissRequest = { confirmation = null },
			title = {
				Text(
					stringResource(
						if (pending.accept)
							R.string.substitution_requests_accept_title
						else
							R.string.substitution_requests_decline_title
					)
				)
			},
			text = {
				Text(
					stringResource(
						if (pending.accept)
							R.string.substitution_requests_accept_message
						else
							R.string.substitution_requests_decline_message
					)
				)
			},
			confirmButton = {
				TextButton(
					onClick = {
						confirmation = null
						if (pending.accept) onAccept(pending.request) else onDecline(pending.request)
					}
				) {
					Text(
						stringResource(
							if (pending.accept)
								R.string.substitution_requests_accept
							else
								R.string.substitution_requests_decline
						)
					)
				}
			},
			dismissButton = {
				TextButton(onClick = { confirmation = null }) {
					Text(stringResource(R.string.all_cancel))
				}
			}
		)
	}
}

private data class Confirmation(
	val request: SubstitutionRequestUi,
	val accept: Boolean
)

@Composable
private fun SubstitutionRequestCard(
	request: SubstitutionRequestUi,
	actionInProgress: Boolean,
	onAccept: () -> Unit,
	onDecline: () -> Unit,
) {
	Card(modifier = Modifier.fillMaxWidth()) {
		Column(
			modifier = Modifier.padding(12.dp),
			verticalArrangement = Arrangement.spacedBy(4.dp)
		) {
			Row(
				modifier = Modifier.fillMaxWidth(),
				horizontalArrangement = Arrangement.SpaceBetween,
				verticalAlignment = Alignment.CenterVertically
			) {
				Text(
					text = request.subject ?: stringResource(R.string.substitution_requests_no_subject),
					style = MaterialTheme.typography.titleMedium
				)
				Text(
					text = stateLabel(request.state),
					style = MaterialTheme.typography.labelMedium,
					color = MaterialTheme.colorScheme.primary
				)
			}

			val dateFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
			val timeFormatter = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
			val start = request.start
			val end = request.end
			if (start != null) {
				val day = dateFormatter.format(start)
				val time = if (end != null) {
					stringResource(
						R.string.parents_day_time_range,
						timeFormatter.format(start),
						timeFormatter.format(end)
					)
				} else {
					timeFormatter.format(start)
				}
				Text(
					text = stringResource(R.string.substitution_requests_when, day, time),
					style = MaterialTheme.typography.bodyMedium
				)
			}

			if (request.classes.isNotEmpty()) {
				Text(
					text = stringResource(
						R.string.substitution_requests_classes,
						request.classes.joinToString(", ")
					),
					style = MaterialTheme.typography.bodyMedium
				)
			}
			if (request.rooms.isNotEmpty()) {
				Text(
					text = stringResource(
						R.string.substitution_requests_rooms,
						request.rooms.joinToString(", ")
					),
					style = MaterialTheme.typography.bodyMedium
				)
			}
			request.teacher?.let { teacher ->
				Text(
					text = stringResource(R.string.substitution_requests_teacher, teacher),
					style = MaterialTheme.typography.bodyMedium
				)
			}
			request.asked?.let { asked ->
				val declined = request.declined ?: 0
				Text(
					text = stringResource(
						R.string.substitution_requests_stats,
						asked,
						declined
					),
					style = MaterialTheme.typography.bodySmall
				)
			}

			if (request.canRespond) {
				Row(
					modifier = Modifier
						.fillMaxWidth()
						.padding(top = 4.dp),
					horizontalArrangement = Arrangement.spacedBy(
						8.dp,
						Alignment.End
					)
				) {
					OutlinedButton(
						onClick = onDecline,
						enabled = !actionInProgress
					) {
						Text(stringResource(R.string.substitution_requests_decline))
					}
					OutlinedButton(
						onClick = onAccept,
						enabled = !actionInProgress
					) {
						if (actionInProgress) {
							CircularProgressIndicator(
								modifier = Modifier.size(16.dp),
								strokeWidth = 2.dp
							)
						} else {
							Text(stringResource(R.string.substitution_requests_accept))
						}
					}
				}
			}
		}
	}
}

@Composable
private fun stateLabel(state: SubstitutionRequestState): String = stringResource(
	when (state) {
		SubstitutionRequestState.ACCEPTED -> R.string.substitution_requests_state_accepted
		SubstitutionRequestState.ABORTED -> R.string.substitution_requests_state_aborted
		SubstitutionRequestState.DECLINED -> R.string.substitution_requests_state_declined
		SubstitutionRequestState.PENDING -> R.string.substitution_requests_state_pending
		SubstitutionRequestState.EXPIRED -> R.string.substitution_requests_state_expired
		SubstitutionRequestState.TAKEN -> R.string.substitution_requests_state_taken
		SubstitutionRequestState.UNKNOWN -> R.string.substitution_requests_state_unknown
	}
)
