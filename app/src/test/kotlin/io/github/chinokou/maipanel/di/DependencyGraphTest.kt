package io.github.chinokou.maipanel.di

import androidx.test.ext.junit.runners.AndroidJUnit4
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import io.github.chinokou.maipanel.core.common.lock.AppLockState
import io.github.chinokou.maipanel.core.network.session.IssuedSecretSink
import io.github.chinokou.maipanel.core.network.session.SecretProvider
import io.github.chinokou.maipanel.core.session.SessionCredentialCache
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import javax.inject.Inject

/**
 * 依赖注入装配的约束（docs/ARCHITECTURE.md §6.1 第 3 条、§9.2）。
 *
 * 凭证缓存只有一个实例，同时是工厂的凭证来源、签发凭证接收方与控制器使用的缓存；应用锁状态也只有
 * 一个实例。装配成两份时本测试失败。
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class)
class DependencyGraphTest {
    @get:Rule
    val hiltRule: HiltAndroidRule = HiltAndroidRule(this)

    @Inject
    lateinit var secretProvider: SecretProvider

    @Inject
    lateinit var issuedSecretSink: IssuedSecretSink

    @Inject
    lateinit var credentialCache: SessionCredentialCache

    @Inject
    lateinit var firstLockState: AppLockState

    @Inject
    lateinit var secondLockState: AppLockState

    @Before
    fun inject() {
        hiltRule.inject()
    }

    @Test
    fun credentialCacheIsSharedByFactoryAndController() {
        assertSame("凭证来源必须与控制器使用的缓存是同一实例", credentialCache, secretProvider)
        assertSame("签发凭证接收方必须与控制器使用的缓存是同一实例", credentialCache, issuedSecretSink)
    }

    @Test
    fun appLockStateIsOneInstance() {
        assertSame("应用锁状态必须是单例", firstLockState, secondLockState)
    }
}
