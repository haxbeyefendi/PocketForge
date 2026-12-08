package com.pocketforge.app.ui.chat

import com.pocketforge.core.model.ModelInfo
import com.pocketforge.core.model.chat.MessageRole
import com.pocketforge.core.model.chat.MessageStatus
import com.pocketforge.core.model.chat.ReasoningEffort
import com.pocketforge.core.model.connectivity.ConnectionStatus
import com.pocketforge.core.model.connectivity.ConnectivityObserver
import com.pocketforge.core.model.connectivity.ConnectivityState
import com.pocketforge.core.model.provider.AuthHeaderStyle
import com.pocketforge.core.model.provider.ProviderError
import com.pocketforge.core.model.provider.ProviderErrorKind
import com.pocketforge.core.model.provider.ProviderKind
import com.pocketforge.core.model.provider.ProviderProfile
import com.pocketforge.core.model.provider.ProviderProtocol
import com.pocketforge.data.provider.ApiKeyVault
import com.pocketforge.data.provider.ProviderProfileRepository
import com.pocketforge.data.provider.StoredApiKey
import com.pocketforge.provider.chat.ChatEvent
import com.pocketforge.provider.chat.ChatProviderConfig
import com.pocketforge.provider.chat.ChatRequest
import com.pocketforge.provider.chat.LlmProvider
import com.pocketforge.provider.chat.LlmProviderFactory
import com.pocketforge.safety.SecretRedactor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModelTest {

    private lateinit var dispatcher: TestDispatcher

    @Before
    fun setUp() {
        dispatcher = StandardTestDispatcher()
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun sendStreamsDeltasIntoAssistantMessage() = runTest(dispatcher) {
        val llm = FakeLlm {
            flowOf(
                ChatEvent.Started,
                ChatEvent.TextDelta("Hel"),
                ChatEvent.TextDelta("lo"),
                ChatEvent.Completed,
            )
        }
        val factory = FakeFactory(llm)
        val vm = viewModel(factory = factory)
        advanceUntilIdle()

        vm.onDraftChange("Hi there")
        vm.send()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(listOf(MessageRole.USER, MessageRole.ASSISTANT), state.messages.map { it.role })
        assertEquals("Hi there", state.messages[0].content)
        assertEquals("Hello", state.messages[1].content)
        assertEquals(MessageStatus.COMPLETE, state.messages[1].status)
        assertFalse(state.isStreaming)
        assertEquals("", state.draft)
        assertNull(state.failure)
        assertEquals(1, factory.createCount)

        val request = llm.requests.single()
        assertEquals("test-model", request.modelId)
        assertEquals(ReasoningEffort.MEDIUM, request.effort)
        assertEquals(listOf("Hi there"), request.messages.map { it.content })
    }

    @Test
    fun providerFailureKeepsPartialTextAndRedactsDetail() = runTest(dispatcher) {
        val error = ProviderError(
            kind = ProviderErrorKind.INVALID_API_KEY,
            httpStatus = 401,
            providerErrorCode = "invalid_api_key",
            userMessage = "Invalid or expired API key.",
            technicalDetail = "HTTP 401 · Authorization: Bearer sk-secret-123456789",
            retryable = false,
            retryAfterSeconds = null,
            modelId = null,
            providerProfileId = null,
        )
        val vm = viewModel(
            factory = FakeFactory(
                FakeLlm {
                    flowOf(
                        ChatEvent.Started,
                        ChatEvent.TextDelta("partial"),
                        ChatEvent.Failed(error),
                    )
                },
            ),
        )
        advanceUntilIdle()

        vm.onDraftChange("Hi")
        vm.send()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(MessageStatus.FAILED, state.messages.last().status)
        assertEquals("partial", state.messages.last().content)
        assertFalse(state.isStreaming)
        assertEquals(ChatFailureKind.PROVIDER, state.failure?.kind)
        assertEquals("Invalid or expired API key.", state.failure?.message)

        val detail = state.failure?.technicalDetail
        assertNotNull(detail)
        assertFalse(detail!!.contains("sk-secret"))
        assertTrue(detail.contains("[REDACTED]"))
    }

    @Test
    fun stopCancelsStreamAndKeepsText() = runTest(dispatcher) {
        val vm = viewModel(
            factory = FakeFactory(
                FakeLlm {
                    flow {
                        emit(ChatEvent.Started)
                        emit(ChatEvent.TextDelta("partial"))
                        awaitCancellation()
                    }
                },
            ),
        )
        advanceUntilIdle()

        vm.onDraftChange("Hi")
        vm.send()
        advanceUntilIdle()

        vm.stop()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(MessageStatus.CANCELLED, state.messages.last().status)
        assertEquals("partial", state.messages.last().content)
        assertFalse(state.isStreaming)
    }

    @Test
    fun offlineSendAddsNoMessageAndCreatesNoProvider() = runTest(dispatcher) {
        val factory = FakeFactory(FakeLlm { flowOf(ChatEvent.Completed) })
        val vm = viewModel(status = ConnectionStatus.OFFLINE, factory = factory)
        advanceUntilIdle()

        vm.onDraftChange("Hi")
        vm.send()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertTrue(state.isOffline)
        assertTrue(state.messages.isEmpty())
        assertEquals(ChatFailureKind.OFFLINE, state.failure?.kind)
        assertEquals(0, factory.createCount)
    }

    @Test
    fun sendWithoutProviderSurfacesProviderFailure() = runTest(dispatcher) {
        val factory = FakeFactory(FakeLlm { flowOf(ChatEvent.Completed) })
        val vm = viewModel(profiles = emptyList(), factory = factory)
        advanceUntilIdle()

        vm.onDraftChange("Hi")
        vm.send()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertFalse(state.hasProvider)
        assertTrue(state.messages.isEmpty())
        assertEquals(ChatFailureKind.NO_PROVIDER, state.failure?.kind)
        assertEquals(0, factory.createCount)
    }

    @Test
    fun unsupportedProtocolFailsTheAssistantMessage() = runTest(dispatcher) {
        val vm = viewModel(factory = FakeFactory(null))
        advanceUntilIdle()

        vm.onDraftChange("Hi")
        vm.send()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(ChatFailureKind.UNSUPPORTED_PROTOCOL, state.failure?.kind)
        assertEquals(MessageStatus.FAILED, state.messages.last().status)
    }

    @Test
    fun effortChangeNeverSendsAndAppliesToNextMessage() = runTest(dispatcher) {
        val llm = FakeLlm { flowOf(ChatEvent.Completed) }
        val vm = viewModel(factory = FakeFactory(llm))
        advanceUntilIdle()

        vm.setEffort(ReasoningEffort.XHIGH)
        advanceUntilIdle()

        assertEquals(ReasoningEffort.XHIGH, vm.uiState.value.effort)
        assertTrue(vm.uiState.value.messages.isEmpty())
        assertFalse(vm.uiState.value.isEffortSheetVisible)

        vm.onDraftChange("Hi")
        vm.send()
        advanceUntilIdle()

        assertEquals(ReasoningEffort.XHIGH, llm.requests.single().effort)
    }

    @Test
    fun retryDropsFailedAssistantAndStreamsAgain() = runTest(dispatcher) {
        var attempt = 0
        val llm = FakeLlm {
            attempt += 1
            if (attempt == 1) {
                flowOf(
                    ChatEvent.Started,
                    ChatEvent.Failed(
                        ProviderError(
                            kind = ProviderErrorKind.SERVER_ERROR,
                            httpStatus = 500,
                            providerErrorCode = "server_error",
                            userMessage = "The provider had a problem.",
                            technicalDetail = null,
                            retryable = true,
                            retryAfterSeconds = null,
                            modelId = null,
                            providerProfileId = null,
                        ),
                    ),
                )
            } else {
                flowOf(ChatEvent.Started, ChatEvent.TextDelta("ok"), ChatEvent.Completed)
            }
        }
        val factory = FakeFactory(llm)
        val vm = viewModel(factory = factory)
        advanceUntilIdle()

        vm.onDraftChange("Hi")
        vm.send()
        advanceUntilIdle()
        assertEquals(MessageStatus.FAILED, vm.uiState.value.messages.last().status)

        vm.retry()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(2, factory.createCount)
        assertEquals(listOf(MessageRole.USER, MessageRole.ASSISTANT), state.messages.map { it.role })
        assertEquals(MessageStatus.COMPLETE, state.messages.last().status)
        assertEquals("ok", state.messages.last().content)
        assertNull(state.failure)
    }

    @Test
    fun newChatClearsMessagesAndResetsEffort() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()

        vm.setEffort(ReasoningEffort.MAX)
        vm.onDraftChange("Hi")
        vm.send()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.messages.isNotEmpty())

        vm.startNewChat()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertTrue(state.messages.isEmpty())
        assertEquals("", state.draft)
        assertFalse(state.isStreaming)
        assertEquals(ReasoningEffort.DEFAULT, state.effort)
        assertTrue(state.hasProvider)
    }

    private fun viewModel(
        profiles: List<ProviderProfile> = listOf(profile()),
        status: ConnectionStatus = ConnectionStatus.ONLINE,
        factory: FakeFactory = FakeFactory(FakeLlm { flowOf(ChatEvent.Completed) }),
    ): ChatViewModel = ChatViewModel(
        repository = FakeProfiles(profiles),
        vault = FakeVault(),
        connectivity = FakeConnectivity(status),
        providerFactory = factory,
        redactor = SecretRedactor(),
        now = { 0L },
    )

    private fun profile(): ProviderProfile = ProviderProfile(
        id = "provider-1",
        displayName = "Test Provider",
        kind = ProviderKind.CUSTOM,
        protocol = ProviderProtocol.OPENAI_COMPATIBLE,
        baseUrl = "https://api.example.com/v1",
        apiKeyRef = "ref",
        apiKeyHint = "7890",
        authHeaderStyle = AuthHeaderStyle.BEARER,
        authHeaderName = null,
        customHeaders = emptyMap(),
        defaultModelId = "test-model",
        logoUrl = null,
        timeoutSeconds = 30,
        contextWindowTokens = null,
        isEnabled = true,
        createdAtEpochMillis = 0L,
        updatedAtEpochMillis = 0L,
    )
}

private class FakeProfiles(initial: List<ProviderProfile>) : ProviderProfileRepository {
    private val flow = MutableStateFlow(initial)
    override val profiles: Flow<List<ProviderProfile>> = flow

    override suspend fun get(id: String): ProviderProfile? = flow.value.firstOrNull { it.id == id }

    override suspend fun save(profile: ProviderProfile, newApiKey: CharArray?): ProviderProfile =
        throw UnsupportedOperationException("not used in chat tests")

    override suspend fun duplicate(id: String, newDisplayName: String): ProviderProfile? = null

    override suspend fun setEnabled(id: String, enabled: Boolean): Boolean = false

    override suspend fun delete(id: String): Boolean = false
}

private class FakeVault : ApiKeyVault {
    override suspend fun store(profileId: String, apiKey: CharArray): StoredApiKey =
        throw UnsupportedOperationException("not used in chat tests")

    override suspend fun reveal(reference: String): CharArray = "sk-test-1234567890".toCharArray()

    override suspend fun hint(reference: String): String? = "7890"

    override suspend fun delete(reference: String) = Unit

    override suspend fun exists(reference: String): Boolean = true
}

private class FakeConnectivity(status: ConnectionStatus) : ConnectivityObserver {
    private val mutable = MutableStateFlow(
        ConnectivityState(status = status, transport = emptySet(), lastCheckedAt = null),
    )
    override val state: Flow<ConnectivityState> = mutable

    override suspend fun refresh(): ConnectivityState = mutable.value
}

private class FakeFactory(private val llm: LlmProvider?) : LlmProviderFactory {
    var createCount: Int = 0
        private set

    override fun create(config: ChatProviderConfig): LlmProvider? {
        createCount += 1
        return llm
    }
}

private class FakeLlm(private val events: (ChatRequest) -> Flow<ChatEvent>) : LlmProvider {
    val requests = mutableListOf<ChatRequest>()

    override val id: String = "fake"

    override suspend fun listModels(): List<ModelInfo> = emptyList()

    override fun stream(request: ChatRequest): Flow<ChatEvent> {
        requests += request
        return events(request)
    }

    override suspend fun countTokensEstimate(request: ChatRequest): Long = 1L
}
