package com.mnzonex.sonara.core.player

import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource

@UnstableApi
class ChunkedDataSourceFactory(
    private val upstream: DataSource.Factory
) : DataSource.Factory {
    override fun createDataSource(): DataSource =
        ChunkedDataSource(upstream.createDataSource())
}
