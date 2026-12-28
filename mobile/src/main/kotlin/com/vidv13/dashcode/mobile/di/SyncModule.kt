package com.vidv13.dashcode.mobile.di

import com.vidv13.dashcode.mobile.scan.DeviceQrSource
import com.vidv13.dashcode.mobile.scan.QrSource
import com.vidv13.dashcode.mobile.sync.DataLayerWatchSync
import com.vidv13.dashcode.mobile.sync.WatchSync
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
interface SyncModule {
    @Binds
    fun bindWatchSync(impl: DataLayerWatchSync): WatchSync

    @Binds
    fun bindQrSource(impl: DeviceQrSource): QrSource
}
