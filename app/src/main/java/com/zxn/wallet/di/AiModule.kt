package com.zxn.wallet.di

import com.zxn.wallet.ai.assistant.RoutingLanguageModel
import com.zxn.wallet.ai.assistant.LanguageModel
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AiModule {
    @Binds @Singleton abstract fun bindLanguageModel(impl: RoutingLanguageModel): LanguageModel
}
