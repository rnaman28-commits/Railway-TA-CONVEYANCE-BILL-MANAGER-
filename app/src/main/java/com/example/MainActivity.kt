package com.example

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil.compose.AsyncImage
import com.example.auth.AuthScreen
import com.example.auth.authStateFlow
import com.example.auth.performGoogleSignOut
import com.example.data.BillFormatters
import com.example.data.LocalPreferencesManager
import com.example.data.OcrAndExportHelper
import com.example.data.RailwayRepository
import com.example.data.UiState
import com.example.ui.screens.ConveyanceScreen
import com.example.ui.screens.DutyDiaryScreen
import com.example.ui.screens.HelpRulesScreen
import com.example.ui.screens.HistorySummaryScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.PhotoScanScreen
import com.example.ui.screens.PinAppLockOverlay
import com.example.ui.screens.PrintPreviewScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.RailwaySplashOverlay
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TaBillScreen
import com.example.ui.theme.BrassGoldLight
import com.example.ui.theme.RailwayNavy
import com.example.ui.theme.RailwayTaTheme
import com.example.viewmodel.RailwayUiSnapshot
import com.example.viewmodel.RailwayViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import java.io.File

enum class RailwayDestination(val route: String, val title: String) {
    HOME("home", "Indian Railways"),
    TA("ta", "TA Bill Entry"),
    CONV("conv", "अनुषंगिक बिल"),
    DIARY("diary", "Duty Diary"),
    PHOTO_SCAN("photoscan", "Photo Scan Print"),
    PREVIEW("preview", "GA 31 Print / PDF"),
    PROFILE("profile", "Profile & Cloud Sync"),
    HISTORY("history", "History & Summary"),
    SETTINGS("settings", "Settings & Storage"),
    HELP("help", "Railway Rules & Portals")
}

private data class NavTab(
    val dest: RailwayDestination,
    val label: String,
    val icon: ImageVector
)

private val PRIMARY_TABS = listOf(
    NavTab(RailwayDestination.HOME, "Home", Icons.Default.Home),
    NavTab(RailwayDestination.TA, "TA Bill", Icons.Default.CalendarMonth),
    NavTab(RailwayDestination.CONV, "Conv", Icons.Default.DirectionsBus),
    NavTab(RailwayDestination.DIARY, "Diary", Icons.Default.MenuBook),
    NavTab(RailwayDestination.PREVIEW, "Print", Icons.Default.Print),
    NavTab(RailwayDestination.PROFILE, "Profile", Icons.Default.Person)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RailwayTaTheme {
                RailwayRootApp()
            }
        }
    }
}

@Composable
fun RailwayRootApp() {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    var showSplash by remember { mutableStateOf(true) }

    Box(modifier = Modifier.fillMaxSize()) {
        val user = currentUser
        if (user == null) {
            AuthScreen(onAuthSuccess = {})
        } else {
            key(user.uid) {
                AuthenticatedRailwayShell(currentUser = user)
            }
        }

        if (showSplash) {
            RailwaySplashOverlay(onFinished = { showSplash = false })
        }
    }
}

@Composable
private fun AuthenticatedRailwayShell(currentUser: FirebaseUser) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    // Keyed by currentUser.uid so account switching cleanly recreates ViewModel & Firestore listeners
    val viewModel: RailwayViewModel = viewModel(
        key = currentUser.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                RailwayViewModel(
                    repository = RailwayRepository(db),
                    localPrefs = LocalPreferencesManager(app),
                    currentUserId = currentUser.uid,
                    userDisplayName = currentUser.displayName
                )
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val isOnline = rememberNetworkConnectivityState()

    val backStack = remember { mutableStateListOf(RailwayDestination.HOME) }
    val currentDest = backStack.lastOrNull() ?: RailwayDestination.HOME
    var previewType by remember { mutableStateOf("TA") }
    var isPinLocked by remember { mutableStateOf(false) }
    var pinInitialized by remember { mutableStateOf(false) }

    val snapshot = (uiState as? UiState.Success)?.data ?: RailwayUiSnapshot()

    // Check PIN lock on initial load once prefs arrive
    LaunchedEffect(snapshot.prefs.appPin) {
        if (!pinInitialized && snapshot.prefs.appPin.length == 4) {
            isPinLocked = true
            pinInitialized = true
        }
    }

    LaunchedEffect(Unit) {
        viewModel.toastFlow.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    fun navigateTo(dest: RailwayDestination) {
        if (currentDest != dest) {
            if (dest == RailwayDestination.HOME) {
                backStack.clear()
                backStack.add(RailwayDestination.HOME)
            } else {
                backStack.add(dest)
            }
        }
    }

    fun navigateBack() {
        if (backStack.size > 1) {
            backStack.removeAt(backStack.lastIndex)
        } else if (currentDest != RailwayDestination.HOME) {
            backStack.clear()
            backStack.add(RailwayDestination.HOME)
        }
    }

    fun exportAndShareBackup() {
        val json = BillFormatters.buildBackupJson(
            activeMonth = snapshot.activeMonth,
            profile = snapshot.profile,
            taEntries = snapshot.taEntries,
            breakdownEntries = snapshot.breakdownEntries,
            convEntries = snapshot.convEntries,
            depotLists = snapshot.effectiveDepots,
            diaryEntries = snapshot.diaryEntries
        )
        val fileName = "Railway_TA_Backup_${snapshot.activeMonth}.json"
        OcrAndExportHelper.shareTextFile(
            context = context,
            fileName = fileName,
            mimeType = "application/json",
            content = json,
            chooserTitle = "Save Railway TA Backup to Google Drive ($fileName)"
        )
        viewModel.logPrintOrShare("Exported Drive backup: $fileName")
    }

    // Hardware BackHandler for all sub-screens
    BackHandler(enabled = currentDest != RailwayDestination.HOME && !isPinLocked) {
        navigateBack()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpanded = maxWidth >= 700.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (isExpanded) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .statusBarsPadding()
                    ) {
                        PRIMARY_TABS.forEach { tab ->
                            NavigationRailItem(
                                selected = currentDest == tab.dest,
                                onClick = {
                                    if (tab.dest == RailwayDestination.PREVIEW) previewType = "TA"
                                    navigateTo(tab.dest)
                                },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                Scaffold(
                    containerColor = RailwayNavy,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    topBar = {
                        RailwayTopHeader(
                            title = currentDest.title,
                            activeYear = snapshot.activeMonth.split("-").firstOrNull() ?: "2026",
                            isOnline = isOnline,
                            showBack = currentDest != RailwayDestination.HOME,
                            hasPin = snapshot.prefs.appPin.length == 4,
                            profileName = snapshot.profile.name.ifBlank { currentUser.displayName ?: "SET PROFILE" },
                            localAvatarPath = snapshot.prefs.profilePhotoPath,
                            googleAvatarUrl = currentUser.photoUrl?.toString(),
                            onBack = { navigateBack() },
                            onQuickLock = {
                                if (snapshot.prefs.appPin.length == 4) {
                                    isPinLocked = true
                                    viewModel.emitToast("App Locked")
                                }
                            },
                            onOpenProfile = { navigateTo(RailwayDestination.PROFILE) }
                        )
                    },
                    bottomBar = {
                        if (!isExpanded) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 4.dp,
                                modifier = Modifier.navigationBarsPadding()
                            ) {
                                PRIMARY_TABS.forEach { tab ->
                                    NavigationBarItem(
                                        selected = currentDest == tab.dest,
                                        onClick = {
                                            if (tab.dest == RailwayDestination.PREVIEW) previewType = "TA"
                                            navigateTo(tab.dest)
                                        },
                                        icon = {
                                            Icon(
                                                imageVector = tab.icon,
                                                contentDescription = tab.label,
                                                modifier = Modifier.size(21.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = tab.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        modifier = Modifier.testTag("nav_${tab.dest.route}")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 680.dp)
                            ) {
                                when (val state = uiState) {
                                    is UiState.Loading -> {
                                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            CircularProgressIndicator()
                                        }
                                    }
                                    is UiState.Error -> {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(24.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.errorContainer,
                                                shape = RoundedCornerShape(18.dp)
                                            ) {
                                                Text(
                                                    text = state.message,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                                    modifier = Modifier.padding(16.dp)
                                                )
                                            }
                                        }
                                    }
                                    is UiState.Success -> {
                                        when (currentDest) {
                                            RailwayDestination.HOME -> HomeDashboardScreen(
                                                snapshot = state.data,
                                                userEmail = currentUser.email,
                                                onChangeMonth = { viewModel.setActiveMonth(it) },
                                                onOpenProfile = { navigateTo(RailwayDestination.PROFILE) },
                                                onOpenTa = { navigateTo(RailwayDestination.TA) },
                                                onOpenConv = { navigateTo(RailwayDestination.CONV) },
                                                onOpenDiary = { navigateTo(RailwayDestination.DIARY) },
                                                onOpenPhotoScan = { navigateTo(RailwayDestination.PHOTO_SCAN) },
                                                onOpenHistory = { navigateTo(RailwayDestination.HISTORY) },
                                                onOpenPrintPreview = { type ->
                                                    previewType = type
                                                    navigateTo(RailwayDestination.PREVIEW)
                                                },
                                                onSaveToDrive = { exportAndShareBackup() },
                                                onOpenSettings = { navigateTo(RailwayDestination.SETTINGS) },
                                                onOpenHelp = { navigateTo(RailwayDestination.HELP) }
                                            )
                                            RailwayDestination.TA -> TaBillScreen(
                                                snapshot = state.data,
                                                viewModel = viewModel,
                                                onOpenPrintTa = {
                                                    previewType = "TA"
                                                    navigateTo(RailwayDestination.PREVIEW)
                                                }
                                            )
                                            RailwayDestination.CONV -> ConveyanceScreen(
                                                snapshot = state.data,
                                                viewModel = viewModel,
                                                onOpenPrintConv = {
                                                    previewType = "CONV"
                                                    navigateTo(RailwayDestination.PREVIEW)
                                                }
                                            )
                                            RailwayDestination.DIARY -> DutyDiaryScreen(
                                                snapshot = state.data,
                                                viewModel = viewModel
                                            )
                                            RailwayDestination.PHOTO_SCAN -> PhotoScanScreen(
                                                snapshot = state.data,
                                                viewModel = viewModel,
                                                onOpenPrintPreview = { type ->
                                                    previewType = type
                                                    navigateTo(RailwayDestination.PREVIEW)
                                                }
                                            )
                                            RailwayDestination.PREVIEW -> PrintPreviewScreen(
                                                snapshot = state.data,
                                                previewType = previewType,
                                                onChangePreviewType = { previewType = it },
                                                viewModel = viewModel
                                            )
                                            RailwayDestination.PROFILE -> ProfileScreen(
                                                snapshot = state.data,
                                                currentUser = currentUser,
                                                viewModel = viewModel,
                                                onSignOut = {
                                                    performGoogleSignOut(
                                                        credentialManager = credentialManager,
                                                        scope = scope
                                                    )
                                                }
                                            )
                                            RailwayDestination.HISTORY -> HistorySummaryScreen(
                                                snapshot = state.data,
                                                viewModel = viewModel,
                                                onSelectMonthAndGoHome = { ym ->
                                                    viewModel.setActiveMonth(ym)
                                                    navigateTo(RailwayDestination.HOME)
                                                }
                                            )
                                            RailwayDestination.SETTINGS -> SettingsScreen(
                                                snapshot = state.data,
                                                viewModel = viewModel,
                                                onExportBackupShare = { exportAndShareBackup() }
                                            )
                                            RailwayDestination.HELP -> HelpRulesScreen()
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (isPinLocked && snapshot.prefs.appPin.length == 4) {
            PinAppLockOverlay(
                expectedPin = snapshot.prefs.appPin,
                onUnlocked = { isPinLocked = false }
            )
        }
    }
}

@Composable
private fun RailwayTopHeader(
    title: String,
    activeYear: String,
    isOnline: Boolean,
    showBack: Boolean,
    hasPin: Boolean,
    profileName: String,
    localAvatarPath: String,
    googleAvatarUrl: String?,
    onBack: () -> Unit,
    onQuickLock: () -> Unit,
    onOpenProfile: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(RailwayNavy)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            if (showBack) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.14f))
                        .testTag("top_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Navigate Back",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = if (isOnline) Color(0xFF10B981).copy(alpha = 0.22f) else Color(0xFFF59E0B).copy(alpha = 0.25f),
                        shape = CircleShape
                    ) {
                        Text(
                            text = if (isOnline) "● Online" else "● Offline",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isOnline) Color(0xFFA7F3D0) else Color(0xFFFDE68A),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = "Cloud + Offline • $activeYear",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFBFDBFE),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (hasPin) {
                IconButton(
                    onClick = onQuickLock,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                        .testTag("quick_lock_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Lock App Now",
                        tint = BrassGoldLight,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenProfile)
                    .padding(2.dp)
                    .testTag("header_profile_button")
            ) {
                val avatarModel: Any? = when {
                    localAvatarPath.isNotBlank() && File(localAvatarPath).exists() -> File(localAvatarPath)
                    !googleAvatarUrl.isNullOrBlank() -> googleAvatarUrl
                    else -> null
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .border(1.5.dp, BrassGoldLight, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (avatarModel != null) {
                        AsyncImage(
                            model = avatarModel,
                            contentDescription = "Profile Avatar",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            text = profileName.take(2).uppercase(),
                            style = MaterialTheme.typography.labelLarge,
                            color = BrassGoldLight,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Text(
                    text = profileName.uppercase().take(10),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.9f),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun rememberNetworkConnectivityState(): Boolean {
    val context = LocalContext.current
    var isConnected by remember { mutableStateOf(checkNetworkNow(context)) }

    DisposableEffect(context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { isConnected = true }
            override fun onLost(network: Network) { isConnected = checkNetworkNow(context) }
        }
        if (cm != null) {
            try {
                val request = NetworkRequest.Builder()
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .build()
                cm.registerNetworkCallback(request, callback)
            } catch (_: Exception) {}
        }
        onDispose {
            try { cm?.unregisterNetworkCallback(callback) } catch (_: Exception) {}
        }
    }
    return isConnected
}

private fun checkNetworkNow(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}
