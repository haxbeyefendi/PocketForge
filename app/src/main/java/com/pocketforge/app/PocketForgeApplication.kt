package com.pocketforge.app

import android.app.Application
import com.pocketforge.agent.coreAgentModule
import com.pocketforge.app.ui.approval.ToolApprovalViewModel
import com.pocketforge.app.ui.chat.ChatViewModel
import com.pocketforge.app.ui.safety.SafetySettingsViewModel
import com.pocketforge.app.ui.screens.providers.ProviderSetupViewModel
import com.pocketforge.app.ui.skills.SkillsViewModel
import com.pocketforge.connectivity.connectivityModule
import com.pocketforge.data.di.dataModule
import com.pocketforge.provider.connection.providerApiModule
import com.pocketforge.safety.safetyModule
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.core.context.startKoin
import org.koin.dsl.module

class PocketForgeApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@PocketForgeApplication)
            modules(
                coreModule,
                dataModule,
                providerApiModule,
                connectivityModule,
                safetyModule,
                coreAgentModule,
                appModule,
            )
        }
    }
}

private val coreModule = module {
    // Feature modules are registered here in later phases.
}

private val appModule = module {
    viewModel {
        ProviderSetupViewModel(
            repository = get(),
            vault = get(),
            connectionTester = get(),
            redactor = get(),
        )
    }
    viewModel {
        ChatViewModel(
            repository = get(),
            vault = get(),
            connectivity = get(),
            providerFactory = get(),
            redactor = get(),
        )
    }
    viewModel {
        ToolApprovalViewModel(coordinator = get())
    }
    viewModel {
        SkillsViewModel(repository = get(), importer = get())
    }
    viewModel {
        SafetySettingsViewModel(store = get())
    }
}
