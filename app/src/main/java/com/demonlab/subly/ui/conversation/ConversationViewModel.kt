package com.demonlab.subly.ui.conversation

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.demonlab.subly.data.Message
import com.demonlab.subly.data.SmsRepository
import com.demonlab.subly.sms.Notifications
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ConversationUiState(
  val messages: List<Message> = emptyList(),
  val threadId: Long = 0,
  val address: String = "",
  val displayName: String? = null,
  val loading: Boolean = true,
  val sending: Boolean = false,
  val draft: String = "",
  val error: Boolean = false,
)

sealed interface ConversationEvent {
  data object SendFailed : ConversationEvent
  data object Deleted : ConversationEvent
}

class ConversationViewModel(
  private val repository: SmsRepository,
  private val appContext: Context,
  threadId: Long,
  address: String,
) : ViewModel() {

  private var currentThreadId = threadId
  private var currentAddress = address

  private val _state = MutableStateFlow(
    ConversationUiState(threadId = threadId, address = address),
  )
  val state: StateFlow<ConversationUiState> = _state.asStateFlow()

  private val _events = Channel<ConversationEvent>(Channel.BUFFERED)
  val events = _events.receiveAsFlow()

  init {
    viewModelScope.launch {
      repository.observeChanges().collectLatest {
        load()
      }
    }
  }

  private suspend fun load() {
    runCatching {
      if (currentThreadId <= 0 && currentAddress.isNotBlank()) {
        currentThreadId = repository.getOrCreateThreadId(currentAddress)
      }

      val messages = repository.loadMessages(currentThreadId, currentAddress)
      if (currentAddress.isBlank()) {
        currentAddress = messages.lastOrNull { it.address.isNotBlank() }?.address.orEmpty()
      }

      val name = repository.displayName(currentAddress)
      val hasUnread = messages.any { !it.isOutgoing && !it.read }
      _state.update {
        it.copy(
          messages = messages,
          threadId = currentThreadId,
          address = currentAddress,
          displayName = name,
          loading = false,
          error = false,
        )
      }

      if (currentThreadId > 0) {
        if (hasUnread) {
          repository.markThreadRead(currentThreadId)
        }
        Notifications.cancel(appContext, currentThreadId, currentAddress)
      }
    }.onFailure {
      _state.update { it.copy(loading = false, error = true) }
    }
  }

  fun setDraft(text: String) {
    _state.update { it.copy(draft = text) }
  }

  fun refresh() {
    viewModelScope.launch { load() }
  }

  fun send() {
    val snapshot = _state.value
    val text = snapshot.draft
    if (text.isBlank() || snapshot.sending || snapshot.address.isBlank()) return

    _state.update { it.copy(sending = true, draft = "") }
    viewModelScope.launch {
      repository.sendMessage(snapshot.address, text)
        .onSuccess {
          _state.update { it.copy(sending = false) }
        }
        .onFailure {
          _state.update { current ->
            current.copy(
              sending = false,
              draft = if (current.draft.isBlank()) text else current.draft,
            )
          }
          _events.send(ConversationEvent.SendFailed)
        }
    }
  }

  fun deleteConversation() {
    val threadId = _state.value.threadId
    if (threadId <= 0) return
    viewModelScope.launch {
      if (repository.deleteConversation(threadId)) {
        Notifications.cancel(appContext, threadId, _state.value.address)
        _events.send(ConversationEvent.Deleted)
      }
    }
  }

  companion object {
    fun factory(
      repository: SmsRepository,
      context: Context,
      threadId: Long,
      address: String,
    ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
      @Suppress("UNCHECKED_CAST")
      override fun <T : ViewModel> create(modelClass: Class<T>): T =
        ConversationViewModel(
          repository = repository,
          appContext = context.applicationContext,
          threadId = threadId,
          address = address,
        ) as T
    }
  }
}
