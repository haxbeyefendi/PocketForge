package com.pocketforge.app.ui.screens.providers

import com.pocketforge.core.model.provider.AuthHeaderStyle
import com.pocketforge.core.model.provider.ConnectionTestState
import com.pocketforge.core.model.provider.ProviderField
import com.pocketforge.core.model.provider.ProviderKind
import com.pocketforge.core.model.provider.ProviderPreset
import com.pocketforge.core.model.provider.ProviderProfile
import com.pocketforge.core.model.provider.ProviderProtocol
import com.pocketforge.core.model.provider.ProviderValidationError
import com.pocketforge.data.provider.ApiKeyVault
import com.pocketforge.data.provider.ProviderProfileRepository
import com.pocketforge.data.provider.StoredApiKey
import com.pocketforge.provider.connection.ConnectionTestOutcome
import com.pocketforge.provider.connection.ConnectionTestRequest
import com.pocketforge.provider.connection.ProviderConnectionTester
import com.pocketforge.safety.SecretRedactor
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProviderSetupViewModelTest {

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
    fun openPresetUsesPresetDefaults() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()

        vm.openPreset(ProviderPreset.OPENAI)

        val editor = vm.uiState.value.editor
        assertNotNull(editor)
        assertEquals(ProviderKind.PRESET_OPENAI, editor!!.draft.kind)
        assertEquals("OpenAI", editor.draft.displayName)
        assertEquals("https://api.openai.com/v1", editor.draft.baseUrl)
        assertTrue(editor.isNew)
        assertEquals(ConnectionTestState.Idle, vm.uiState.value.connectionTest)
    }

    @Test
    fun openCustomProviderStartsEmpty() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()

        vm.openCustomProvider()

        val draft = vm.uiState.value.editor!!.draft
        assertEquals(ProviderKind.CUSTOM, draft.kind)
        assertEquals("", draft.displayName)
        assertEquals("", draft.baseUrl)
        assertEquals("", draft.modelId)
    }

    @Test
    fun testConnectionRejectsInvalidUrlBeforeCallingTester() = runTest(dispatcher) {
        val tester = FakeTester()
        val vm = viewModel(tester = tester)
        advanceUntilIdle()
        vm.openPreset(ProviderPreset.OPENAI)
        val draft = vm.uiState.value.editor!!.draft
        vm.updateDraft(draft.copy(baseUrl = "http://example.com"))

        vm.testConnection("sk-1234567890".toCharArray())
        advanceUntilIdle()

        val state = vm.uiState.value
        assertTrue(state.connectionTest is ConnectionTestState.InvalidUrl)
        assertEquals(
            ProviderValidationError.INSECURE_URL,
            state.validationErrors[ProviderField.BASE_URL],
        )
        assertNull(tester.lastRequest)
    }

    @Test
    fun testConnectionTransitionsThroughInProgress() = runTest(dispatcher) {
        val tester = FakeTester()
        val gate = CompletableDeferred<Unit>()
        tester.gate = gate
        tester.outcome = ConnectionTestOutcome.Success(42L)
        val vm = viewModel(tester = tester)
        advanceUntilIdle()
        vm.openPreset(ProviderPreset.OPENAI)
        vm.updateDraft(vm.uiState.value.editor!!.draft.copy(modelId = "gpt-4.1"))

        vm.testConnection("sk-1234567890".toCharArray())

        assertTrue(vm.uiState.value.connectionTest is ConnectionTestState.InProgress)
        runCurrent()
        assertNotNull(tester.lastRequest)
        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(ConnectionTestState.Success(42L), vm.uiState.value.connectionTest)
    }

    @Test
    fun testConnectionMapsAuthenticationFailureAndRedactsDetail() = runTest(dispatcher) {
        val tester = FakeTester()
        tester.outcome = ConnectionTestOutcome.HttpError(
            statusCode = 401,
            detail = "Authorization: Bearer sk-abcdef1234567890",
        )
        val vm = viewModel(tester = tester)
        advanceUntilIdle()
        vm.openPreset(ProviderPreset.OPENAI)
        vm.updateDraft(vm.uiState.value.editor!!.draft.copy(modelId = "gpt-4.1"))

        vm.testConnection("sk-1234567890".toCharArray())
        advanceUntilIdle()

        val state = vm.uiState.value.connectionTest
        assertTrue(state is ConnectionTestState.AuthenticationFailure)
        val detail = (state as ConnectionTestState.AuthenticationFailure).detail!!
        assertTrue(detail.contains("[REDACTED]"))
        assertFalse(detail.contains("sk-abcdef1234567890"))
    }

    @Test
    fun testConnectionMapsTimeoutNetworkAndProviderErrors() = runTest(dispatcher) {
        val timeoutTester = FakeTester().apply {
            outcome = ConnectionTestOutcome.HttpError(408, "request timed out")
        }
        val timeoutVm = viewModel(tester = timeoutTester)
        advanceUntilIdle()
        timeoutVm.openPreset(ProviderPreset.OPENAI)
        timeoutVm.updateDraft(timeoutVm.uiState.value.editor!!.draft.copy(modelId = "gpt-4.1"))
        timeoutVm.testConnection("sk-1234567890".toCharArray())
        advanceUntilIdle()
        assertTrue(timeoutVm.uiState.value.connectionTest is ConnectionTestState.Timeout)

        val networkTester = FakeTester().apply {
            outcome = ConnectionTestOutcome.NetworkUnavailable("network unreachable")
        }
        val networkVm = viewModel(tester = networkTester)
        advanceUntilIdle()
        networkVm.openPreset(ProviderPreset.OPENAI)
        networkVm.updateDraft(networkVm.uiState.value.editor!!.draft.copy(modelId = "gpt-4.1"))
        networkVm.testConnection("sk-1234567890".toCharArray())
        advanceUntilIdle()
        assertTrue(networkVm.uiState.value.connectionTest is ConnectionTestState.NetworkUnavailable)

        val providerTester = FakeTester().apply {
            outcome = ConnectionTestOutcome.HttpError(503, "upstream unavailable")
        }
        val providerVm = viewModel(tester = providerTester)
        advanceUntilIdle()
        providerVm.openPreset(ProviderPreset.OPENAI)
        providerVm.updateDraft(providerVm.uiState.value.editor!!.draft.copy(modelId = "gpt-4.1"))
        providerVm.testConnection("sk-1234567890".toCharArray())
        advanceUntilIdle()
        val providerState = providerVm.uiState.value.connectionTest
        assertTrue(providerState is ConnectionTestState.ProviderError)
        assertEquals(503, (providerState as ConnectionTestState.ProviderError).statusCode ?: -1)
    }

    @Test
    fun testConnectionRequiresKeyForPreset() = runTest(dispatcher) {
        val tester = FakeTester()
        val vm = viewModel(tester = tester)
        advanceUntilIdle()
        vm.openPreset(ProviderPreset.OPENAI)
        vm.updateDraft(vm.uiState.value.editor!!.draft.copy(modelId = "gpt-4.1"))

        vm.testConnection(null)
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(ConnectionTestState.Idle, state.connectionTest)
        assertEquals(
            ProviderValidationError.API_KEY_REQUIRED,
            state.validationErrors[ProviderField.API_KEY],
        )
        assertNull(tester.lastRequest)
    }

    @Test
    fun saveRejectsMissingModelAndWipesKey() = runTest(dispatcher) {
        val repository = FakeRepository()
        val vm = viewModel(repository = repository)
        advanceUntilIdle()
        vm.openPreset(ProviderPreset.OPENAI)
        vm.updateDraft(vm.uiState.value.editor!!.draft.copy(modelId = ""))
        val key = "sk-1234567890".toCharArray()

        vm.save(key)
        advanceUntilIdle()

        assertEquals(0, repository.saveCount)
        assertTrue(key.all { it == '\u0000' })
        assertEquals(
            ProviderValidationError.REQUIRED,
            vm.uiState.value.validationErrors[ProviderField.MODEL_ID],
        )
        assertNotNull(vm.uiState.value.editor)
    }

    @Test
    fun saveSuccessClearsEditorAndPlaintext() = runTest(dispatcher) {
        val repository = FakeRepository()
        val vm = viewModel(repository = repository)
        advanceUntilIdle()
        vm.openPreset(ProviderPreset.OPENAI)
        vm.updateDraft(vm.uiState.value.editor!!.draft.copy(modelId = "gpt-4.1"))
        val key = "sk-1234567890".toCharArray()

        vm.save(key)
        advanceUntilIdle()

        val state = vm.uiState.value
        assertNull(state.editor)
        assertEquals(ProviderSetupMessage.PROFILE_SAVED, state.message)
        assertEquals(1, repository.saveCount)
        assertTrue(key.all { it == '\u0000' })
        assertNotNull(repository.lastSaved!!.apiKeyRef)
        assertFalse(state.toString().contains("sk-1234567890"))
    }

    @Test
    fun saveFailureKeepsEditorAndWipesKey() = runTest(dispatcher) {
        val repository = FakeRepository().apply { failSave = true }
        val vm = viewModel(repository = repository)
        advanceUntilIdle()
        vm.openPreset(ProviderPreset.OPENAI)
        vm.updateDraft(vm.uiState.value.editor!!.draft.copy(modelId = "gpt-4.1"))
        val key = "sk-1234567890".toCharArray()

        vm.save(key)
        advanceUntilIdle()

        val state = vm.uiState.value
        assertNotNull(state.editor)
        assertFalse(state.editor!!.isSaving)
        assertEquals(ProviderSetupMessage.SAVE_FAILED, state.message)
        assertTrue(key.all { it == '\u0000' })
        assertFalse(state.toString().contains("sk-1234567890"))
    }

    @Test
    fun saveCustomProviderAllowsNoKey() = runTest(dispatcher) {
        val repository = FakeRepository()
        val vm = viewModel(repository = repository)
        advanceUntilIdle()
        vm.openCustomProvider()
        vm.updateDraft(
            vm.uiState.value.editor!!.draft.copy(
                displayName = "Local",
                baseUrl = "http://localhost:8080/v1",
                modelId = "local-model",
            ),
        )

        vm.save(null)
        advanceUntilIdle()

        val saved = repository.lastSaved
        assertNotNull(saved)
        assertEquals("Local", saved!!.displayName)
        assertEquals("http://localhost:8080/v1", saved.baseUrl)
        assertNull(saved.apiKeyRef)
        assertNull(vm.uiState.value.editor)
        assertEquals(ProviderSetupMessage.PROFILE_SAVED, vm.uiState.value.message)
    }

    @Test
    fun testConnectionUsesStoredKeyWithoutPuttingItInState() = runTest(dispatcher) {
        val profile = profile(apiKeyRef = "vault-p1", apiKeyHint = "7890")
        val repository = FakeRepository(listOf(profile))
        val vault = FakeVault().apply { values["vault-p1"] = "sk-stored-1234567890" }
        val tester = FakeTester()
        val vm = viewModel(repository = repository, vault = vault, tester = tester)
        advanceUntilIdle()
        vm.openProfile(profile)

        vm.testConnection(null)
        advanceUntilIdle()

        assertEquals("sk-stored-1234567890", tester.lastRequest!!.apiKey)
        assertTrue(vm.uiState.value.connectionTest is ConnectionTestState.Success)
        assertFalse(vm.uiState.value.toString().contains("sk-stored-1234567890"))
    }

    @Test
    fun replacingKeyUsesNewKeyForTestAndSave() = runTest(dispatcher) {
        val profile = profile(apiKeyRef = "vault-p1", apiKeyHint = "7890")
        val repository = FakeRepository(listOf(profile))
        val vault = FakeVault().apply { values["vault-p1"] = "sk-stored-1234567890" }
        val tester = FakeTester()
        val vm = viewModel(repository = repository, vault = vault, tester = tester)
        advanceUntilIdle()
        vm.openProfile(profile)
        vm.beginReplaceApiKey()
        assertTrue(vm.uiState.value.editor!!.replacingApiKey)

        val newKey = "sk-new-1234567890".toCharArray()
        vm.testConnection(newKey)
        advanceUntilIdle()
        assertEquals("sk-new-1234567890", tester.lastRequest!!.apiKey)

        vm.save(newKey)
        advanceUntilIdle()

        assertNull(vm.uiState.value.editor)
        assertEquals("sk-new-1234567890", repository.lastNewKey)
        assertNotNull(repository.lastSaved!!.apiKeyRef)
        assertEquals(ProviderSetupMessage.PROFILE_SAVED, vm.uiState.value.message)
    }

    @Test
    fun deletingOpenProfileClosesEditor() = runTest(dispatcher) {
        val profile = profile()
        val repository = FakeRepository(listOf(profile))
        val vm = viewModel(repository = repository)
        advanceUntilIdle()
        vm.openProfile(profile)

        vm.delete(profile)
        advanceUntilIdle()

        assertNull(vm.uiState.value.editor)
        assertEquals(ProviderSetupMessage.PROFILE_DELETED, vm.uiState.value.message)
        assertTrue(repository.deletedIds.contains(profile.id))
    }

    @Test
    fun duplicateReportsSuccessAndFailure() = runTest(dispatcher) {
        val profile = profile()
        val copy = profile.copy(id = "copy-id", displayName = "Copy")
        val repository = FakeRepository(listOf(profile)).apply { duplicateResult = copy }
        val vm = viewModel(repository = repository)
        advanceUntilIdle()

        vm.duplicate(profile, "Copy")
        advanceUntilIdle()

        assertEquals("Copy", repository.duplicateName)
        assertEquals(ProviderSetupMessage.PROFILE_DUPLICATED, vm.uiState.value.message)

        vm.dismissMessage()
        repository.duplicateResult = null
        vm.duplicate(profile, "Copy")
        advanceUntilIdle()
        assertEquals(ProviderSetupMessage.DUPLICATE_FAILED, vm.uiState.value.message)
    }

    @Test
    fun toggleFailureIsReported() = runTest(dispatcher) {
        val profile = profile()
        val repository = FakeRepository(listOf(profile)).apply { setEnabledResult = false }
        val vm = viewModel(repository = repository)
        advanceUntilIdle()

        vm.setEnabled(profile, false)
        advanceUntilIdle()

        assertEquals(profile.id to false, repository.enabledCalls.single())
        assertEquals(ProviderSetupMessage.TOGGLE_FAILED, vm.uiState.value.message)
    }

    @Test
    fun editorSessionsChangeAcrossProviders() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()

        vm.openPreset(ProviderPreset.OPENAI)
        val first = vm.uiState.value.editor!!.sessionId
        vm.closeEditor()
        vm.openCustomProvider()
        val second = vm.uiState.value.editor!!.sessionId

        assertNotEquals(first, second)
    }

    private fun viewModel(
        repository: FakeRepository = FakeRepository(),
        vault: FakeVault = FakeVault(),
        tester: FakeTester = FakeTester(),
    ) = ProviderSetupViewModel(
        repository = repository,
        vault = vault,
        connectionTester = tester,
        redactor = SecretRedactor(),
        now = { 1_000L },
        newId = { "new-id" },
    )

    private fun profile(
        id: String = "p1",
        displayName: String = "Provider",
        apiKeyRef: String? = null,
        apiKeyHint: String? = null,
    ) = ProviderProfile(
        id = id,
        displayName = displayName,
        kind = ProviderKind.PRESET_OPENAI,
        protocol = ProviderProtocol.OPENAI_COMPATIBLE,
        baseUrl = "https://api.openai.com/v1",
        apiKeyRef = apiKeyRef,
        apiKeyHint = apiKeyHint,
        authHeaderStyle = AuthHeaderStyle.BEARER,
        authHeaderName = null,
        customHeaders = emptyMap(),
        defaultModelId = "gpt-4.1",
        logoUrl = null,
        timeoutSeconds = 60,
        contextWindowTokens = null,
        isEnabled = true,
        createdAtEpochMillis = 100L,
        updatedAtEpochMillis = 100L,
    )

    private class FakeRepository(
        initial: List<ProviderProfile> = emptyList(),
    ) : ProviderProfileRepository {
        private val state = MutableStateFlow(initial)
        override val profiles: Flow<List<ProviderProfile>> = state

        var failSave: Boolean = false
        var saveCount: Int = 0
        var lastSaved: ProviderProfile? = null
        var lastNewKey: String? = null
        var duplicateName: String? = null
        var duplicateResult: ProviderProfile? = null
        var setEnabledResult: Boolean = true
        val enabledCalls = mutableListOf<Pair<String, Boolean>>()
        val deletedIds = mutableListOf<String>()

        override suspend fun get(id: String): ProviderProfile? =
            state.value.firstOrNull { it.id == id }

        override suspend fun save(
            profile: ProviderProfile,
            newApiKey: CharArray?,
        ): ProviderProfile {
            saveCount++
            if (failSave) {
                newApiKey?.fill('\u0000')
                throw IllegalStateException("save failed")
            }
            val newKey = newApiKey?.concatToString()?.takeIf { it.isNotBlank() }
            lastNewKey = newKey
            newApiKey?.fill('\u0000')

            val existing = state.value.firstOrNull { it.id == profile.id }
            val reference = when {
                newKey != null -> "vault-${profile.id}-$saveCount"
                profile.apiKeyRef != null -> profile.apiKeyRef
                else -> existing?.apiKeyRef
            }
            val saved = profile.copy(apiKeyRef = reference, apiKeyHint = null)
            lastSaved = saved
            state.value = state.value.filterNot { it.id == saved.id } + saved
            return saved
        }

        override suspend fun duplicate(id: String, newDisplayName: String): ProviderProfile? {
            duplicateName = newDisplayName
            return duplicateResult
        }

        override suspend fun setEnabled(id: String, enabled: Boolean): Boolean {
            enabledCalls += id to enabled
            return setEnabledResult
        }

        override suspend fun delete(id: String): Boolean {
            deletedIds += id
            state.value = state.value.filterNot { it.id == id }
            return true
        }
    }

    private class FakeVault : ApiKeyVault {
        val values = mutableMapOf<String, String>()

        override suspend fun store(profileId: String, apiKey: CharArray): StoredApiKey {
            val text = apiKey.concatToString()
            apiKey.fill('\u0000')
            val reference = "vault-$profileId"
            values[reference] = text
            return StoredApiKey(
                reference = reference,
                hint = text.takeLast(4).takeIf { text.length >= 12 },
            )
        }

        override suspend fun reveal(reference: String): CharArray? =
            values[reference]?.toCharArray()

        override suspend fun hint(reference: String): String? =
            values[reference]?.let { text -> text.takeLast(4).takeIf { text.length >= 12 } }

        override suspend fun delete(reference: String) {
            values.remove(reference)
        }

        override suspend fun exists(reference: String): Boolean = values.containsKey(reference)
    }

    private class FakeTester : ProviderConnectionTester {
        var outcome: ConnectionTestOutcome = ConnectionTestOutcome.Success(12L)
        var gate: CompletableDeferred<Unit>? = null
        var lastRequest: ConnectionTestRequest? = null

        override suspend fun test(request: ConnectionTestRequest): ConnectionTestOutcome {
            lastRequest = request
            gate?.await()
            return outcome
        }
    }
}
