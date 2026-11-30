package com.xjtu.toolbox.data

import com.xjtu.toolbox.update.AppUpdater
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [35])
class CredentialStoreChannelMigrationTest {

    @Test
    fun retiredChannelsFallBackToCloudflare() {
        val app = RuntimeEnvironment.getApplication()
        val store = CredentialStore(app)
        assertEquals(AppUpdater.CHANNEL_CLOUDFLARE, store.updateChannel)

        // Gitee、阿里云已下线：旧版本存下的值一律落到 Cloudflare。
        for (retired in listOf("gitee", "aliyun")) {
            store.updateChannel = AppUpdater.CHANNEL_GITHUB
            store.updateChannel = retired
            assertEquals(AppUpdater.CHANNEL_CLOUDFLARE, store.updateChannel)
        }

        store.updateChannel = AppUpdater.CHANNEL_GITHUB
        assertEquals(AppUpdater.CHANNEL_GITHUB, store.updateChannel)

        store.updateChannel = AppUpdater.CHANNEL_CLOUDFLARE
        assertEquals(AppUpdater.CHANNEL_CLOUDFLARE, store.updateChannel)
    }
}
