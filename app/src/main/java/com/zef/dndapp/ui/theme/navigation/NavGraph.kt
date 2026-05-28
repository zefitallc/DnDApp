package com.zef.dndapp.ui.theme.navigation

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.*
import com.zef.dndapp.domain.model.UserRole
import com.zef.dndapp.ui.theme.screens.*
import com.zef.dndapp.viewmodel.MainViewModel

@Composable
fun NavGraph() {

    val navController = rememberNavController()

    val mainViewModel: MainViewModel = viewModel()

    NavHost(
        navController = navController,
        startDestination = Routes.HOME
    ) {

        composable(Routes.HOME) {

            HomeScreen(
                onStartClick = {
                    navController.navigate(Routes.MODE_SELECT)
                }
            )
        }

        composable(Routes.MODE_SELECT) {

            ModeSelectScreen(

                onMasterClick = {

                    mainViewModel.setRole(UserRole.MASTER)

                    navController.navigate(Routes.MASTER)
                },

                onPlayerClick = {

                    mainViewModel.setRole(UserRole.PLAYER)

                    navController.navigate(Routes.PLAYER)
                }
            )
        }

        composable(Routes.MASTER) {
            MasterScreen()
        }

        composable(Routes.PLAYER) {
            PlayerScreen()
        }
    }
}