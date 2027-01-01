package dev.venthen.space

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.clerk.api.Clerk
import dagger.hilt.android.AndroidEntryPoint
import dev.venthen.space.ui.navigation.VenthenRoot
import dev.venthen.space.ui.theme.VenthenSpaceTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (BuildConfig.CLERK_PUBLISHABLE_KEY.isNotBlank()) {
            Clerk.attachActivity(this)
        }
        enableEdgeToEdge()
        setContent {
            VenthenSpaceTheme {
                VenthenRoot()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (BuildConfig.CLERK_PUBLISHABLE_KEY.isNotBlank()) {
            Clerk.attachActivity(this)
        }
    }
}
