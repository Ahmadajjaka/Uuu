package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.i18n.LocalNovaStrings
import com.example.ui.components.GlobalFloatingVoiceFab
import com.example.ui.components.NovaBackdrop
import com.example.ui.components.VoiceAssistantSheet
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AgentsScreen
import com.example.ui.screens.ApprovalGateScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.FilesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LifeScreen
import com.example.ui.screens.LocalModelsScreen
import com.example.ui.screens.MemoryScreen
import com.example.ui.screens.NovaRoutes
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SignInGateScreen
import com.example.ui.screens.WelcomeBonusDialog
import com.example.ui.theme.LocalNovaPalette
import com.example.ui.theme.NovaTheme
import com.example.ui.viewmodel.ChatViewModel
import com.example.ui.viewmodel.NovaAppViewModel
import com.example.ui.viewmodel.WorkspaceViewModel

private data class NavEntry(
  val route: String,
  val label: String,
  val icon: ImageVector,
)

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    val container = (application as NovaApplication).container

    setContent {
      val appVm: NovaAppViewModel = viewModel(factory = NovaAppViewModel.factory(container))
      val chatVm: ChatViewModel = viewModel(factory = ChatViewModel.factory(container))
      val workspaceVm: WorkspaceViewModel = viewModel(factory = WorkspaceViewModel.factory(container))

      val settings by appVm.settings.collectAsStateWithLifecycle()
      val authUser by appVm.authUser.collectAsStateWithLifecycle()
      val userAccount by appVm.userAccount.collectAsStateWithLifecycle()
      val isAuthBusy by appVm.isAuthBusy.collectAsStateWithLifecycle()
      val showWelcomeDialog by appVm.showWelcomeDialog.collectAsStateWithLifecycle()
      val statusMessage by appVm.statusMessage.collectAsStateWithLifecycle()

      val snackbarHostState = remember { SnackbarHostState() }
      LaunchedEffect(statusMessage) {
        val msg = statusMessage
        if (!msg.isNullOrBlank()) {
          snackbarHostState.showSnackbar(msg)
          appVm.clearStatusMessage()
        }
      }

      NovaTheme(language = settings.language, themeStyle = settings.themeStyle) {
        NovaBackdrop(modifier = Modifier.fillMaxSize()) {
          key(authUser?.uid) {
            when {
              authUser == null -> {
                Scaffold(
                  containerColor = Color.Transparent,
                  contentWindowInsets = WindowInsets.safeDrawing,
                  snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                ) { innerPadding ->
                  Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    SignInGateScreen(
                      settings = settings,
                      isBusy = isAuthBusy,
                      onToggleLanguage = { appVm.toggleLanguage() },
                      onSelectTheme = { appVm.setThemeStyle(it) },
                      onSignInGoogle = { act -> appVm.signInWithGoogle(act) },
                    )
                  }
                }
              }

              userAccount?.isApproved != true -> {
                Scaffold(
                  containerColor = Color.Transparent,
                  contentWindowInsets = WindowInsets.safeDrawing,
                  snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                ) { innerPadding ->
                  Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    ApprovalGateScreen(
                      settings = settings,
                      account = userAccount,
                      email = authUser?.email,
                      onToggleLanguage = { appVm.toggleLanguage() },
                      onSelectTheme = { appVm.setThemeStyle(it) },
                      onSaveAccessNote = { appVm.saveAccessNote(it) },
                      onApplyReferralCode = { appVm.applyReferralCode(it) },
                      onSignOut = { appVm.signOut() },
                    )
                  }
                }
              }

              else -> {
                NovaAppShell(
                  appVm = appVm,
                  chatVm = chatVm,
                  workspaceVm = workspaceVm,
                  snackbarHostState = snackbarHostState,
                )
              }
            }

            if (showWelcomeDialog && userAccount != null) {
              WelcomeBonusDialog(
                account = userAccount!!,
                language = settings.language,
                onApplyReferralCode = { appVm.applyReferralCode(it) },
                onDismiss = { appVm.dismissWelcomeDialog() },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun NovaAppShell(
  appVm: NovaAppViewModel,
  chatVm: ChatViewModel,
  workspaceVm: WorkspaceViewModel,
  snackbarHostState: SnackbarHostState,
) {
  val strings = LocalNovaStrings.current
  val palette = LocalNovaPalette.current
  val navController = rememberNavController()
  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = navBackStackEntry?.destination?.route

  val settings by appVm.settings.collectAsStateWithLifecycle()
  val authUser by appVm.authUser.collectAsStateWithLifecycle()
  val userAccount by appVm.userAccount.collectAsStateWithLifecycle()
  val myReferrals by appVm.myReferrals.collectAsStateWithLifecycle()
  val adminUsers by appVm.adminUsers.collectAsStateWithLifecycle()
  val adminCards by appVm.adminCards.collectAsStateWithLifecycle()
  val adminReferrals by appVm.adminReferrals.collectAsStateWithLifecycle()
  val voiceUiState by appVm.voiceUiState.collectAsStateWithLifecycle()
  val loadedLocalModelId by appVm.loadedLocalModelId.collectAsStateWithLifecycle()
  val isOnline by appVm.isOnline.collectAsStateWithLifecycle()
  val voiceOverlayVisible by appVm.voiceOverlayVisible.collectAsStateWithLifecycle()
  val voiceSession by appVm.voiceSession.collectAsStateWithLifecycle()
  val orbState by appVm.orbState.collectAsStateWithLifecycle()
  val backendCapabilities by appVm.backendCapabilities.collectAsStateWithLifecycle()

  val conversations by chatVm.conversations.collectAsStateWithLifecycle()
  val activeThreadId by chatVm.activeThreadId.collectAsStateWithLifecycle()
  val messages by chatVm.messages.collectAsStateWithLifecycle()
  val isGenerating by chatVm.isGenerating.collectAsStateWithLifecycle()
  val selectedAgentId by chatVm.selectedAgentId.collectAsStateWithLifecycle()
  val pendingAttachment by chatVm.pendingAttachment.collectAsStateWithLifecycle()
  val pendingCloudConsent by chatVm.pendingCloudConsent.collectAsStateWithLifecycle()
  val chatSearchQuery by chatVm.searchQuery.collectAsStateWithLifecycle()

  val memories by workspaceVm.memories.collectAsStateWithLifecycle()
  val memoryQuery by workspaceVm.memoryQuery.collectAsStateWithLifecycle()
  val memoryCategoryFilter by workspaceVm.memoryCategoryFilter.collectAsStateWithLifecycle()
  val indexedFiles by workspaceVm.indexedFiles.collectAsStateWithLifecycle()
  val fileActionOutput by workspaceVm.fileActionOutput.collectAsStateWithLifecycle()
  val isFileBusy by workspaceVm.isFileBusy.collectAsStateWithLifecycle()
  val lifeItems by workspaceVm.lifeItems.collectAsStateWithLifecycle()
  val lifeCommandFeedback by workspaceVm.lifeCommandFeedback.collectAsStateWithLifecycle()
  val localModels by workspaceVm.localModels.collectAsStateWithLifecycle()
  val deviceMemory by workspaceVm.deviceMemory.collectAsStateWithLifecycle()
  val modelFeedback by workspaceVm.modelFeedback.collectAsStateWithLifecycle()
  val activeWorkflow by workspaceVm.activeWorkflow.collectAsStateWithLifecycle()
  val agentRuns by workspaceVm.agentRuns.collectAsStateWithLifecycle()
  val usageLogs by workspaceVm.usageLogs.collectAsStateWithLifecycle()

  fun navigateTo(route: String) {
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  val isAdmin = userAccount?.isAdmin == true
  val compactNavItems =
    buildList {
      add(NavEntry(NovaRoutes.HOME, strings.navHome, Icons.Rounded.Home))
      add(NavEntry(NovaRoutes.CHAT, strings.navChat, Icons.AutoMirrored.Rounded.Chat))
      add(NavEntry(NovaRoutes.MEMORY, strings.navMemory, Icons.Rounded.Psychology))
      add(NavEntry(NovaRoutes.LIFE, strings.navLife, Icons.Rounded.CalendarToday))
      if (isAdmin) {
        add(NavEntry(NovaRoutes.ADMIN, strings.navAdmin, Icons.Rounded.AdminPanelSettings))
      } else {
        add(NavEntry(NovaRoutes.SETTINGS, strings.navSettings, Icons.Rounded.Settings))
      }
    }

  val allRailItems =
    buildList {
      add(NavEntry(NovaRoutes.HOME, strings.navHome, Icons.Rounded.Home))
      add(NavEntry(NovaRoutes.CHAT, strings.navChat, Icons.AutoMirrored.Rounded.Chat))
      add(NavEntry(NovaRoutes.MEMORY, strings.navMemory, Icons.Rounded.Psychology))
      add(NavEntry(NovaRoutes.FILES, strings.navFiles, Icons.Rounded.FolderOpen))
      add(NavEntry(NovaRoutes.LIFE, strings.navLife, Icons.Rounded.CalendarToday))
      add(NavEntry(NovaRoutes.AGENTS, strings.navAgents, Icons.Rounded.SmartToy))
      add(NavEntry(NovaRoutes.MODELS, strings.navModels, Icons.Rounded.Memory))
      add(NavEntry(NovaRoutes.SETTINGS, strings.navSettings, Icons.Rounded.Settings))
      if (isAdmin) {
        add(NavEntry(NovaRoutes.ADMIN, strings.navAdmin, Icons.Rounded.AdminPanelSettings))
      }
    }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 600.dp

    Scaffold(
      containerColor = Color.Transparent,
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      bottomBar = {
        if (!useRail) {
          NavigationBar(containerColor = palette.glass.copy(alpha = 0.96f)) {
            compactNavItems.forEach { item ->
              val selected =
                navBackStackEntry?.destination?.hierarchy?.any { it.route == item.route } == true
              NavigationBarItem(
                selected = selected,
                onClick = { navigateTo(item.route) },
                icon = { Icon(item.icon, contentDescription = item.label) },
                label = { Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                colors =
                  NavigationBarItemDefaults.colors(
                    selectedIconColor = palette.accentSecondary,
                    selectedTextColor = palette.accentSecondary,
                    indicatorColor = palette.accentPrimaryContainer,
                    unselectedIconColor = palette.textMuted,
                    unselectedTextColor = palette.textMuted,
                  ),
                modifier = Modifier.testTag("bottom_nav_${item.route}"),
              )
            }
          }
        }
      },
      floatingActionButton = {
        val fabModifier =
          if (currentRoute == NovaRoutes.CHAT) Modifier.padding(bottom = 70.dp)
          else Modifier
        GlobalFloatingVoiceFab(
          orbState = orbState,
          onClick = { appVm.openVoiceOverlay() },
          modifier = fabModifier,
        )
      },
    ) { innerPadding ->
      Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        if (useRail) {
          NavigationRail(
            containerColor = palette.glass.copy(alpha = 0.92f),
            contentColor = palette.textPrimary,
            modifier = Modifier.fillMaxHeight(),
          ) {
            allRailItems.forEach { item ->
              val selected =
                navBackStackEntry?.destination?.hierarchy?.any { it.route == item.route } == true
              NavigationRailItem(
                selected = selected,
                onClick = { navigateTo(item.route) },
                icon = { Icon(item.icon, contentDescription = item.label) },
                label = { Text(item.label, maxLines = 1) },
                colors =
                  NavigationRailItemDefaults.colors(
                    selectedIconColor = palette.accentSecondary,
                    selectedTextColor = palette.accentSecondary,
                    indicatorColor = palette.accentPrimaryContainer,
                    unselectedIconColor = palette.textMuted,
                    unselectedTextColor = palette.textMuted,
                  ),
                modifier = Modifier.testTag("rail_nav_${item.route}"),
              )
            }
          }
        }

        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
          NavHost(
            navController = navController,
            startDestination = NovaRoutes.HOME,
            modifier = Modifier.fillMaxSize(),
          ) {
            composable(NovaRoutes.HOME) {
              HomeScreen(
                settings = settings,
                userAccount = userAccount,
                isOnline = isOnline,
                orbState = orbState,
                rmsLevel = voiceUiState.rmsLevel,
                loadedLocalModelId = loadedLocalModelId,
                recentConversations = conversations,
                lifeItems = lifeItems,
                onToggleLanguage = { appVm.toggleLanguage() },
                onSelectTheme = { appVm.setThemeStyle(it) },
                onSelectRouterMode = { appVm.setRouterMode(it) },
                onOpenVoiceOverlay = { appVm.openVoiceOverlay() },
                onOpenChat = { convId ->
                  if (convId != null) chatVm.selectThread(convId)
                  else chatVm.createNewThread(strings.newChat)
                  navigateTo(NovaRoutes.CHAT)
                },
                onNavigate = { navigateTo(it) },
              )
            }

            composable(NovaRoutes.CHAT) {
              ChatScreen(
                settings = settings,
                conversations = conversations,
                activeThreadId = activeThreadId,
                messages = messages,
                isGenerating = isGenerating,
                selectedAgentId = selectedAgentId,
                pendingAttachment = pendingAttachment,
                pendingCloudConsent = pendingCloudConsent,
                searchQuery = chatSearchQuery,
                onSearchQueryChange = { chatVm.setSearchQuery(it) },
                onSelectThread = { chatVm.selectThread(it) },
                onCreateNewThread = { chatVm.createNewThread(strings.newChat) },
                onRenameThread = { id, title -> chatVm.renameThread(id, title) },
                onDeleteThread = { chatVm.deleteThread(it) },
                onSelectAgent = { chatVm.selectAgent(it) },
                onSelectRouterMode = { appVm.setRouterMode(it) },
                onAttachUri = { uri, mime -> chatVm.attachUri(uri, mime) },
                onClearAttachment = { chatVm.clearPendingAttachment() },
                onSendMessage = { prompt, web -> chatVm.sendMessage(prompt, settings, allowWebSearch = web) },
                onStopGenerating = { chatVm.stopGeneration() },
                onRetryMessage = { msg, overrideMode -> chatVm.retryOrRegenerate(msg, settings, overrideMode) },
                onSaveToMemory = { chatVm.saveMessageToMemory(it) },
                onSpeakText = { appVm.speakText(it) },
                onApproveCloudConsent = { chatVm.approveCloudConsentAndSend(settings) },
                onDismissCloudConsent = { chatVm.dismissCloudConsent() },
                onOpenModels = { navigateTo(NovaRoutes.MODELS) },
                onNotify = { appVm.showStatusMessage(it) },
              )
            }

            composable(NovaRoutes.MEMORY) {
              MemoryScreen(
                language = settings.language,
                memories = memories,
                searchQuery = memoryQuery,
                categoryFilter = memoryCategoryFilter,
                onSearchChange = { workspaceVm.setMemorySearch(it) },
                onCategoryChange = { workspaceVm.setMemoryCategory(it) },
                onUpsertMemory = { id, title, content, cat, tags ->
                  workspaceVm.upsertMemory(
                    existingId = id,
                    title = title,
                    content = content,
                    category = cat,
                    tagsCsv = tags,
                  )
                },
                onDeleteMemory = { workspaceVm.deleteMemory(it) },
              )
            }

            composable(NovaRoutes.FILES) {
              FilesScreen(
                settings = settings,
                files = indexedFiles,
                fileActionOutput = fileActionOutput,
                isFileBusy = isFileBusy,
                onImportUri = { uri, mime -> workspaceVm.importFile(uri, mime) },
                onDeleteFile = { workspaceVm.deleteFile(it) },
                onGenerateQa = { workspaceVm.generateLocalQaForFile(it) },
                onSaveAsNote = { workspaceVm.saveFileExtractAsNote(it) },
                onAskAboutFile = { file, question, consent ->
                  workspaceVm.askFileWithRouter(file, question, settings, consent)
                },
                onSpeakText = { appVm.speakText(it) },
              )
            }

            composable(NovaRoutes.LIFE) {
              LifeScreen(
                language = settings.language,
                items = lifeItems,
                commandFeedback = lifeCommandFeedback,
                onRunCommand = { workspaceVm.runLifeNaturalCommand(it, settings) },
                onAddLifeItem = { type, title, details, amount ->
                  workspaceVm.addLifeItem(type, title, details, amount = amount)
                },
                onToggleComplete = { workspaceVm.toggleLifeItemComplete(it) },
                onDeleteLifeItem = { workspaceVm.deleteLifeItem(it) },
              )
            }

            composable(NovaRoutes.AGENTS) {
              AgentsScreen(
                settings = settings,
                indexedFiles = indexedFiles,
                activeWorkflow = activeWorkflow,
                agentRuns = agentRuns,
                onStartWorkflow = { agentId, goal, file, allowCloud ->
                  workspaceVm.startAgentWorkflow(agentId, goal, file, settings, allowCloud)
                },
                onApproveStep = { file, allowCloud ->
                  workspaceVm.approveCurrentAgentStep(settings, file, allowCloud)
                },
                onRejectStep = { workspaceVm.rejectCurrentAgentStep() },
              )
            }

            composable(NovaRoutes.MODELS) {
              LocalModelsScreen(
                language = settings.language,
                models = localModels,
                loadedModelId = loadedLocalModelId,
                deviceMemory = deviceMemory,
                modelFeedback = modelFeedback,
                onDownloadModel = { workspaceVm.downloadModel(it) },
                onLoadModel = { workspaceVm.loadLocalModel(it) },
                onUnloadModel = { workspaceVm.unloadLocalModel() },
                onDeleteModel = { workspaceVm.deleteLocalModel(it) },
                onBenchmarkModel = { workspaceVm.benchmarkLocalModel(it) },
                onImportGguf = { uri, name, cat -> workspaceVm.importLocalGguf(uri, name, cat) },
                onClearFeedback = { workspaceVm.clearModelFeedback() },
              )
            }

            composable(NovaRoutes.SETTINGS) {
              SettingsScreen(
                settings = settings,
                authUser = authUser,
                userAccount = userAccount,
                myReferrals = myReferrals,
                backendCapabilities = backendCapabilities,
                usageLogs = usageLogs,
                onSaveCloudConfig = { url, model -> appVm.updateCloudSettings(url, model) },
                onProbeBackend = { appVm.probeBackend() },
                onSelectRouterMode = { appVm.setRouterMode(it) },
                onSelectTheme = { appVm.setThemeStyle(it) },
                onSetWebSearchEnabled = { appVm.setWebSearchEnabled(it) },
                onToggleLanguage = { appVm.toggleLanguage() },
                onUpdateVoiceSettings = { lang, rate -> appVm.updateVoiceSettings(lang, rate) },
                onSetSoundEffects = { appVm.setSoundEffectsEnabled(it) },
                onSetMemoryPolicy = { appVm.setMemoryConsentPolicy(it) },
                onRedeemCard = { appVm.redeemRechargeCard(it) },
                onApplyReferralCode = { appVm.applyReferralCode(it) },
                onSignOut = { appVm.signOut() },
                onExportJson = { workspaceVm.exportAllDataJson() },
                onClearLogs = { workspaceVm.clearUsageAndTempLogs() },
                onNotify = { appVm.showStatusMessage(it) },
              )
            }

            if (isAdmin) {
              composable(NovaRoutes.ADMIN) {
                AdminDashboardScreen(
                  language = settings.language,
                  users = adminUsers,
                  cards = adminCards,
                  referrals = adminReferrals,
                  signingInfo = appVm.signingInfo,
                  onApproveUser = { appVm.adminApproveUser(it) },
                  onBanUser = { appVm.adminBanUser(it) },
                  onTogglePro = { uid, pro -> appVm.adminTogglePro(uid, pro) },
                  onSetPoints = { uid, pts -> appVm.adminSetUserPoints(uid, pts) },
                  onSetQuota = { uid, limit -> appVm.adminSetUserQuota(uid, limit) },
                  onResetUsage = { appVm.adminResetUserUsage(it) },
                  onCreateCard = { code, pts, pro -> appVm.adminCreateRechargeCard(code, pts, pro) },
                  onToggleCardDisabled = { code, dis -> appVm.adminToggleCardDisabled(code, dis) },
                  onNotify = { appVm.showStatusMessage(it) },
                )
              }
            }
          }
        }
      }
    }

    VoiceAssistantSheet(
      visible = voiceOverlayVisible,
      orbState = orbState,
      voiceUiState = voiceUiState,
      voiceSession = voiceSession,
      settings = settings,
      onDismiss = { appVm.closeVoiceOverlay() },
      onStartListening = { appVm.startVoiceCapture() },
      onStopListening = { appVm.stopVoiceCapture() },
      onStopSpeaking = { appVm.stopVoicePlayback() },
      onReplay = { appVm.replayVoiceReply() },
      onToggleVoiceLanguage = {
        val next = if (settings.voiceLanguageTag.startsWith("ar")) "en-US" else "ar-SA"
        appVm.updateVoiceSettings(next, settings.voiceSpeechRate)
      },
    )
  }
}
