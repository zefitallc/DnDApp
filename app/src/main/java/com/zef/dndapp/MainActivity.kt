package com.zef.dndapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.zef.dndapp.ui.theme.DnDAppTheme
import com.zef.dndapp.ui.theme.navigation.NavGraph

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {

            DnDAppTheme {
                NavGraph()
            }
        }
    }
}