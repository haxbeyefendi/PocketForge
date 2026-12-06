package com.pocketforge.core.model.provider

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ProviderValidatorTest {

    @Test
    fun acceptsCompletePresetDraftWithNewKey() {
        val result = ProviderValidator.validate(
            draft = draft(),
            hasStoredApiKey = false,
            hasNewApiKey = true,
            replacingApiKey = false,
        )

        assertTrue(result.isValid)
        assertEquals("https://api.openai.com/v1", result.normalizedBaseUrl)
        assertEquals("Provider", result.trimmedDisplayName)
        assertEquals("gpt-4.1", result.trimmedModelId)
        assertEquals(60, result.timeoutSeconds)
    }

    @Test
    fun presetRequiresApiKeyButCustomDoesNot() {
        val preset = ProviderValidator.validate(
            draft = draft(),
            hasStoredApiKey = false,
            hasNewApiKey = false,
            replacingApiKey = false,
        )
        assertEquals(
            ProviderValidationError.API_KEY_REQUIRED,
            preset.errors[ProviderField.API_KEY],
        )

        val custom = ProviderValidator.validate(
            draft = draft(kind = ProviderKind.CUSTOM),
            hasStoredApiKey = false,
            hasNewApiKey = false,
            replacingApiKey = false,
        )
        assertTrue(custom.isValid)
    }

    @Test
    fun replacingKeyRequiresNewKey() {
        val result = ProviderValidator.validate(
            draft = draft(),
            hasStoredApiKey = true,
            hasNewApiKey = false,
            replacingApiKey = true,
        )
        assertEquals(
            ProviderValidationError.API_KEY_REQUIRED,
            result.errors[ProviderField.API_KEY],
        )
    }

    @Test
    fun storedKeySatisfiesRequirement() {
        val result = ProviderValidator.validate(
            draft = draft(),
            hasStoredApiKey = true,
            hasNewApiKey = false,
            replacingApiKey = false,
        )
        assertTrue(result.isValid)
    }

    @Test
    fun validatesDisplayNameUrlAndModel() {
        val result = ProviderValidator.validate(
            draft = draft(
                displayName = " ",
                baseUrl = "http://api.example.com",
                modelId = "",
            ),
            hasStoredApiKey = true,
            hasNewApiKey = false,
            replacingApiKey = false,
        )

        assertEquals(
            ProviderValidationError.REQUIRED,
            result.errors[ProviderField.DISPLAY_NAME],
        )
        assertEquals(
            ProviderValidationError.INSECURE_URL,
            result.errors[ProviderField.BASE_URL],
        )
        assertEquals(
            ProviderValidationError.REQUIRED,
            result.errors[ProviderField.MODEL_ID],
        )
    }

    @Test
    fun validatesTimeoutAndContextWindow() {
        val timeout = ProviderValidator.validate(
            draft = draft(timeoutSeconds = "4"),
            hasStoredApiKey = true,
            hasNewApiKey = false,
            replacingApiKey = false,
        )
        assertEquals(
            ProviderValidationError.OUT_OF_RANGE,
            timeout.errors[ProviderField.TIMEOUT],
        )

        val nonNumeric = ProviderValidator.validate(
            draft = draft(timeoutSeconds = "abc"),
            hasStoredApiKey = true,
            hasNewApiKey = false,
            replacingApiKey = false,
        )
        assertEquals(
            ProviderValidationError.INVALID_NUMBER,
            nonNumeric.errors[ProviderField.TIMEOUT],
        )

        val context = ProviderValidator.validate(
            draft = draft(contextWindowTokens = "100"),
            hasStoredApiKey = true,
            hasNewApiKey = false,
            replacingApiKey = false,
        )
        assertEquals(
            ProviderValidationError.OUT_OF_RANGE,
            context.errors[ProviderField.CONTEXT_WINDOW],
        )

        val blankDefaults = ProviderValidator.validate(
            draft = draft(timeoutSeconds = "", contextWindowTokens = ""),
            hasStoredApiKey = true,
            hasNewApiKey = false,
            replacingApiKey = false,
        )
        assertEquals(60, blankDefaults.timeoutSeconds)
        assertEquals(null, blankDefaults.contextWindowTokens)
    }

    @Test
    fun validatesOptionalLogoUrl() {
        val invalid = ProviderValidator.validate(
            draft = draft(logoUrl = "http://example.com/logo.png"),
            hasStoredApiKey = true,
            hasNewApiKey = false,
            replacingApiKey = false,
        )
        assertEquals(
            ProviderValidationError.INVALID_LOGO_URL,
            invalid.errors[ProviderField.LOGO_URL],
        )

        val valid = ProviderValidator.validate(
            draft = draft(logoUrl = "https://example.com/logo.png"),
            hasStoredApiKey = true,
            hasNewApiKey = false,
            replacingApiKey = false,
        )
        assertTrue(valid.isValid)
        assertEquals("https://example.com/logo.png", valid.trimmedLogoUrl)
    }

    @Test
    fun validatesCustomAuthHeader() {
        val missing = ProviderValidator.validate(
            draft = draft(authHeaderStyle = AuthHeaderStyle.CUSTOM),
            hasStoredApiKey = true,
            hasNewApiKey = false,
            replacingApiKey = false,
        )
        assertEquals(
            ProviderValidationError.AUTH_HEADER_NAME_REQUIRED,
            missing.errors[ProviderField.AUTH_HEADER_NAME],
        )

        val malformed = ProviderValidator.validate(
            draft = draft(
                authHeaderStyle = AuthHeaderStyle.CUSTOM,
                authHeaderName = "Bad Header",
            ),
            hasStoredApiKey = true,
            hasNewApiKey = false,
            replacingApiKey = false,
        )
        assertEquals(
            ProviderValidationError.INVALID_HEADER,
            malformed.errors[ProviderField.AUTH_HEADER_NAME],
        )
    }

    @Test
    fun rejectsCustomHeaderConflictsAndForbiddenHeaders() {
        val conflict = ProviderValidator.validate(
            draft = draft(
                authHeaderStyle = AuthHeaderStyle.CUSTOM,
                authHeaderName = "X-Provider-Key",
                customHeadersText = "X-Provider-Key: overlapping",
            ),
            hasStoredApiKey = true,
            hasNewApiKey = false,
            replacingApiKey = false,
        )
        assertEquals(
            ProviderValidationError.INVALID_HEADER,
            conflict.errors[ProviderField.CUSTOM_HEADERS],
        )

        val forbidden = ProviderValidator.validate(
            draft = draft(customHeadersText = "Authorization: Bearer secret"),
            hasStoredApiKey = true,
            hasNewApiKey = false,
            replacingApiKey = false,
        )
        assertEquals(
            ProviderValidationError.INVALID_HEADER,
            forbidden.errors[ProviderField.CUSTOM_HEADERS],
        )
    }

    @Test
    fun connectionValidationIgnoresNameAndModel() {
        val result = ProviderValidator.validateConnection(
            draft = draft(displayName = "", modelId = ""),
            hasStoredApiKey = true,
            hasNewApiKey = false,
            replacingApiKey = false,
        )

        assertTrue(result.isValid)
        assertEquals("https://api.openai.com/v1", result.normalizedBaseUrl)
        assertEquals(null, result.trimmedDisplayName)
        assertEquals(null, result.trimmedModelId)
    }

    @Test
    fun connectionValidationStillChecksUrlAndKey() {
        val result = ProviderValidator.validateConnection(
            draft = draft(baseUrl = "http://remote.example.com"),
            hasStoredApiKey = false,
            hasNewApiKey = false,
            replacingApiKey = false,
        )

        assertNotNull(result.errors[ProviderField.BASE_URL])
        assertEquals(
            ProviderValidationError.API_KEY_REQUIRED,
            result.errors[ProviderField.API_KEY],
        )
    }

    private fun draft(
        kind: ProviderKind = ProviderKind.PRESET_OPENAI,
        displayName: String = "Provider",
        baseUrl: String = "https://api.openai.com/v1",
        modelId: String = "gpt-4.1",
        authHeaderStyle: AuthHeaderStyle = AuthHeaderStyle.BEARER,
        authHeaderName: String = "",
        customHeadersText: String = "",
        timeoutSeconds: String = "60",
        contextWindowTokens: String = "",
        logoUrl: String = "",
    ) = ProviderDraft(
        kind = kind,
        displayName = displayName,
        protocol = ProviderProtocol.OPENAI_COMPATIBLE,
        baseUrl = baseUrl,
        authHeaderStyle = authHeaderStyle,
        authHeaderName = authHeaderName,
        customHeadersText = customHeadersText,
        modelId = modelId,
        logoUrl = logoUrl,
        timeoutSeconds = timeoutSeconds,
        contextWindowTokens = contextWindowTokens,
    )
}
