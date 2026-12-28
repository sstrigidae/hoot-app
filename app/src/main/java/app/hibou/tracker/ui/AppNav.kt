package app.hibou.tracker.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.hibou.tracker.R
import app.hibou.tracker.ui.sport.addset.ExercisePickerScreen

internal enum class Tab(
    val route: String,
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int,
) {
    SPORT("sport", R.string.tab_sport, R.drawable.ic_sport),
    ADDICTION("addiction", R.string.tab_addiction, R.drawable.ic_addiction),
}

private const val SETTINGS = "settings"
private const val PICKER = "picker"

@Composable
fun AppNav() {
    val navController = rememberNavController()
    val entry by navController.currentBackStackEntryAsState()
    val currentTab = Tab.entries.find { it.route == entry?.destination?.route }
    val openSettings = { navController.navigate(SETTINGS) { launchSingleTop = true } }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box {
            NavHost(navController, startDestination = Tab.SPORT.route) {
                composable(Tab.SPORT.route) {
                    Box(Modifier.fillMaxSize()) {
                        EmptyScreen(R.string.today, actions = { SettingsButton(openSettings) })
                        // Temporary until the Today screen (task 9).
                        Button(
                            onClick = { navController.navigate(PICKER) { launchSingleTop = true } },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(start = 12.dp, end = 12.dp, bottom = 92.dp)
                                .fillMaxWidth()
                                .heightIn(min = 72.dp),
                        ) {
                            Text(stringResource(R.string.add_set))
                        }
                    }
                }
                composable(Tab.ADDICTION.route) {
                    EmptyScreen(R.string.tab_addiction, actions = { SettingsButton(openSettings) })
                }
                composable(PICKER) {
                    ExercisePickerScreen(
                        onBack = { navController.popBackStack(PICKER, inclusive = true) },
                        // Task 8 opens the set screen here.
                        onSelect = {},
                    )
                }
                composable(SETTINGS) {
                    EmptyScreen(
                        R.string.settings,
                        // Unlike a plain pop, this does nothing on a second tap during the transition.
                        onBack = { navController.popBackStack(SETTINGS, inclusive = true) },
                    )
                }
            }
            if (currentTab != null) {
                TabBar(
                    selected = currentTab,
                    onSelect = { tab ->
                        navController.navigate(tab.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 8.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EmptyScreen(
    @StringRes title: Int,
    onBack: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {},
) {
    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                // TopAppBar insets a title by 16 dp; without a back button the text edge is 20 dp.
                val extraStart = if (onBack == null) 4.dp else 0.dp
                Text(stringResource(title), Modifier.padding(start = extraStart))
            },
            navigationIcon = {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
                    }
                }
            },
            actions = { actions() },
        )
    }
}

@Composable
private fun SettingsButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.settings))
    }
}

@Composable
private fun TabBar(selected: Tab, onSelect: (Tab) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(36.dp),
        color = colors.surfaceContainer,
        shadowElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier
                .padding(6.dp)
                .height(IntrinsicSize.Min)
                .selectableGroup(),
        ) {
            Tab.entries.forEach { tab ->
                val isSelected = tab == selected
                val content = if (isSelected) colors.onSecondaryContainer else colors.onSurfaceVariant
                Surface(
                    modifier = Modifier
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(30.dp))
                        .selectable(isSelected, role = Role.Tab) { onSelect(tab) },
                    color = if (isSelected) colors.secondaryContainer else Color.Transparent,
                    contentColor = content,
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(min = 88.dp)
                            .heightIn(min = 60.dp)
                            .padding(horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(painterResource(tab.icon), contentDescription = null)
                        Text(
                            stringResource(tab.label),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
            }
        }
    }
}
