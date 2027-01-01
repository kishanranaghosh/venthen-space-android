package dev.venthen.space.app

import android.app.Application
import coil3.ImageLoader
import coil3.SingletonImageLoader
import com.clerk.api.Clerk
import com.clerk.api.ClerkConfigurationOptions
import dagger.hilt.android.HiltAndroidApp
import dev.venthen.space.BuildConfig
import javax.inject.Inject

@HiltAndroidApp
class VenthenApplication : Application(), SingletonImageLoader.Factory {

    @Inject
    lateinit var memoryOnlyImageLoader: ImageLoader

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.CLERK_PUBLISHABLE_KEY.isNotBlank()) {
            Clerk.initialize(
                context = this,
                publishableKey = BuildConfig.CLERK_PUBLISHABLE_KEY,
                options = ClerkConfigurationOptions(
                    enableDebugMode = BuildConfig.DEBUG
                )
            )
        }
    }

    override fun newImageLoader(context: android.content.Context): ImageLoader {
        return memoryOnlyImageLoader
    }
}
