package com.orismusic.client.di

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.database.DatabaseProvider
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Singleton

@OptIn(UnstableApi::class)
@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideHttpDataSource(): DefaultHttpDataSource.Factory {
        return DefaultHttpDataSource.Factory()
            .setDefaultRequestProperties(mapOf("User-Agent" to "OrisMusic/1.0"))
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(20000)
            .setReadTimeoutMs(20000)
            // A stream that will not play is either refused at the fetch or refused later; the
            // host and the transfer's start and end say which, without logging any URL.
            .setTransferListener(
                object : androidx.media3.datasource.TransferListener {
                    override fun onTransferInitializing(
                        source: androidx.media3.datasource.DataSource,
                        dataSpec: androidx.media3.datasource.DataSpec,
                        isNetwork: Boolean,
                    ) = Unit

                    override fun onTransferStart(
                        source: androidx.media3.datasource.DataSource,
                        dataSpec: androidx.media3.datasource.DataSpec,
                        isNetwork: Boolean,
                    ) {
                        timber.log.Timber.tag("OrisFetch").i("fetch start host=%s", dataSpec.uri.host)
                    }

                    override fun onBytesTransferred(
                        source: androidx.media3.datasource.DataSource,
                        dataSpec: androidx.media3.datasource.DataSpec,
                        isNetwork: Boolean,
                        bytesTransferred: Int,
                    ) = Unit

                    override fun onTransferEnd(
                        source: androidx.media3.datasource.DataSource,
                        dataSpec: androidx.media3.datasource.DataSpec,
                        isNetwork: Boolean,
                    ) {
                        timber.log.Timber.tag("OrisFetch").i("fetch end host=%s", dataSpec.uri.host)
                    }
                }
            )
    }

    @Provides
    @Singleton
    fun provideApplicationScope(): CoroutineScope {
        return CoroutineScope(SupervisorJob() + Dispatchers.Main)
    }

    @Provides
    @Singleton
    fun provideDatabaseProvider(@ApplicationContext context: Context): DatabaseProvider = StandaloneDatabaseProvider(context)
}

@OptIn(UnstableApi::class)
@Module
@InstallIn(SingletonComponent::class)
object PlaybackModule {

    @Provides
    @Singleton
    @PlayerCache
    fun providePlayerCache(
        @ApplicationContext context: Context,
        databaseProvider: DatabaseProvider,
    ): SimpleCache {
        return SimpleCache(
            context.filesDir.resolve("exoplayer"),
            LeastRecentlyUsedCacheEvictor(100 * 1024 * 1024), // 100MB
            databaseProvider,
        )
    }

    @Provides
    @Singleton
    @DownloadCache
    fun provideDownloadCache(
        @ApplicationContext context: Context,
        databaseProvider: DatabaseProvider,
    ): SimpleCache {
        return SimpleCache(
            context.filesDir.resolve("download"),
            androidx.media3.datasource.cache.NoOpCacheEvictor(), // saved songs stay until removed
            databaseProvider,
        )
    }
}