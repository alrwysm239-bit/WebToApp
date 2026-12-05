package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.SavedTokens
import com.example.data.model.AppExportConfig
import com.example.data.model.AppOrientation
import com.example.data.model.AppSourceMode
import com.example.data.model.BackButtonBehavior
import com.example.data.model.DeployState
import com.example.data.model.HostingProvider
import com.example.domain.HostingDeployer
import com.example.domain.HtmlToolkit
import com.example.domain.ads.GlobalMonetizationConfig
import com.example.domain.ads.WebAdProvider
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalWebForgeColors
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.delay
import java.net.URLEncoder

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.ui.text.AnnotatedString
import com.example.data.model.AiIdentitySuggestion
import com.example.data.model.SubdomainCheckResult
import com.example.domain.apk.CustomKeystoreManager

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HostingDeploySheet(
    projectName: String,
    customDomain: String,
    savedTokens: SavedTokens,
    deployState: DeployState,
    isOffline: Boolean,
    isRtl: Boolean,
    initialProvider: HostingProvider = HostingProvider.FREE_INSTANT,
    isGeneratingIdentity: Boolean = false,
    aiIdentitySuggestion: AiIdentitySuggestion? = null,
    subdomainChecks: Map<String, SubdomainCheckResult> = emptyMap(),
    isCheckingSubdomains: Boolean = false,
    onCheckSubdomains: (List<String>) -> Unit = {},
    onSiteNameChange: (String) -> Unit = {},
    onCustomDomainChange: (String) -> Unit,
    onAutoDetectIdentity: () -> Unit = {},
    onSuggestIdentityWithAi: () -> Unit = {},
    onOpenAiIdentityStudio: () -> Unit = {},
    onDismiss: () -> Unit,
    onDeploy: (HostingProvider, token: String, primaryParam: String, secondaryParam: String, saveToken: Boolean) -> Unit,
    onCopyUrl: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onShowQr: (String) -> Unit,
    onExportZip: (saveToDevice: Boolean) -> Unit,
) {
    val strings = LocalStrings.current
    val ext = LocalWebForgeColors.current
    val clipboard = LocalClipboardManager.current
    val tokenVerifier = remember { HostingDeployer() }
    var selectedProvider by remember(initialProvider) { mutableStateOf(initialProvider) }
    var token by remember { mutableStateOf("") }
    var primaryParam by remember { mutableStateOf("") }
    var secondaryParam by remember { mutableStateOf(HtmlToolkit.slugify(projectName)) }
    var saveTokenLocally by remember { mutableStateOf(true) }
    var showDnsGuide by remember { mutableStateOf(false) }
    var isVerifyingGithub by remember { mutableStateOf(false) }
    var githubTokenValid by remember { mutableStateOf<Boolean?>(null) }

    LaunchedEffect(selectedProvider, savedTokens) {
        githubTokenValid = null
        when (selectedProvider) {
            HostingProvider.FREE_INSTANT -> {
                token = ""
                primaryParam = ""
            }
            HostingProvider.GITHUB_PAGES -> {
                token = savedTokens.githubToken
                primaryParam = savedTokens.githubOwner
                secondaryParam = HtmlToolkit.slugify(projectName)
            }
            HostingProvider.NETLIFY -> {
                token = savedTokens.netlifyToken
                primaryParam = ""
            }
            HostingProvider.VERCEL -> {
                token = savedTokens.vercelToken
                primaryParam = ""
            }
            HostingProvider.CLOUDFLARE_PAGES -> {
                token = savedTokens.cloudflareToken
                primaryParam = savedTokens.cloudflareAccountId
            }
            HostingProvider.FIREBASE_HOSTING -> {
                token = savedTokens.firebaseToken
                primaryParam = savedTokens.firebaseSiteId
            }
        }
    }

    LaunchedEffect(selectedProvider, token) {
        if (selectedProvider != HostingProvider.GITHUB_PAGES || token.isBlank()) {
            isVerifyingGithub = false
            githubTokenValid = null
            return@LaunchedEffect
        }
        isVerifyingGithub = true
        delay(450L)
        val login = tokenVerifier.verifyGitHubToken(token)
        isVerifyingGithub = false
        if (login != null) {
            githubTokenValid = true
            primaryParam = login
        } else {
            githubTokenValid = false
        }
    }

    LockedModalBottomSheet(
        title = strings.directHostingDeploy,
        isRtl = isRtl,
        onDismiss = onDismiss,
        closeButtonTestTag = "hosting_sheet_back_btn",
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            Spacer(modifier = Modifier.height(4.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedGlowButton(
                    text = strings.saveZipToDevice,
                    icon = Icons.Rounded.Download,
                    onClick = { onExportZip(true) },
                    modifier = Modifier.weight(1f),
                    testTag = "save_website_zip_button",
                )
                OutlinedGlowButton(
                    text = strings.shareZip,
                    icon = Icons.Rounded.Share,
                    onClick = { onExportZip(false) },
                    modifier = Modifier.weight(1f),
                    testTag = "share_website_zip_button",
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Website Name, Free Domain & AI Customization Card
            Surface(
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, ext.cardBorder),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AutoAwesome, null, tint = ext.accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isRtl) "هوية الموقع والدومين المجاني بالذكاء" else "Website Identity & Free Domain",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = ext.accent,
                        )
                    }
                    OutlinedTextField(
                        value = projectName,
                        onValueChange = onSiteNameChange,
                        label = { Text(if (isRtl) "اسم الموقع" else "Website Name") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("hosting_site_name_input"),
                    )
                    OutlinedTextField(
                        value = customDomain,
                        onValueChange = onCustomDomainChange,
                        label = { Text(if (isRtl) "رابط / دومين الموقع (اختياري أو مجاني)" else "Free Subdomain / Custom Domain") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("hosting_domain_input"),
                    )
                    val slug = HtmlToolkit.slugify(projectName)
                    val freeDomains = aiIdentitySuggestion?.freeDomains?.takeIf { it.size >= 10 }
                        ?: HtmlToolkit.buildTenFreeDomains(slug)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (isRtl) "10 أسماء نطاق مجانية مقترحة:" else "10 Free Subdomain Ideas:",
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.accent,
                        )
                        TextButton(
                            enabled = !isOffline && !isCheckingSubdomains,
                            onClick = { onCheckSubdomains(freeDomains) },
                        ) {
                            if (isCheckingSubdomains) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(4.dp))
                            }
                            Text(
                                text = if (isRtl) "فحص التوفر 🔍" else "Check Availability 🔍",
                                color = ext.success,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        freeDomains.forEach { dom ->
                            val chk = subdomainChecks[dom]
                            val badge = when (chk?.isAvailable) {
                                true -> " ✓"
                                false -> " ✗"
                                null -> ""
                            }
                            FilterChip(
                                selected = customDomain == dom,
                                onClick = { onCustomDomainChange(dom) },
                                label = { Text("$dom$badge") },
                            )
                        }
                    }
                    val selectedCheck = subdomainChecks[customDomain]
                    if (selectedCheck != null) {
                        Text(
                            text = selectedCheck.statusMessage,
                            style = MaterialTheme.typography.labelSmall,
                            color = when (selectedCheck.isAvailable) {
                                true -> ext.success
                                false -> MaterialTheme.colorScheme.error
                                null -> ext.warning
                            },
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = onAutoDetectIdentity) {
                            Icon(Icons.Rounded.Radar, null, Modifier.size(15.dp), tint = ext.success)
                            Spacer(Modifier.width(4.dp))
                            Text(if (isRtl) "تعرّف تلقائي" else "Auto-Detect", color = ext.success)
                        }
                        TextButton(
                            onClick = onSuggestIdentityWithAi,
                            enabled = !isOffline && !isGeneratingIdentity,
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(15.dp), tint = ext.accent)
                            Spacer(Modifier.width(4.dp))
                            Text(
                                if (isGeneratingIdentity) (if (isRtl) "جاري الاقتراح..." else "Thinking...")
                                else (if (isRtl) "اقتراح اسم ودومين ✨" else "AI Name & Domain ✨"),
                                color = ext.accent,
                            )
                        }
                    }
                    TextButton(onClick = onOpenAiIdentityStudio) {
                        Text(if (isRtl) "تخصيص الموقع بالكامل في استوديو Gemini ↗" else "Customize Full Site in Gemini Studio ↗", color = ext.accent)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 5 Cloud Hosting Providers
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HostingProvider.entries.forEach { prov ->
                    FilterChip(
                        selected = selectedProvider == prov,
                        onClick = { selectedProvider = prov },
                        label = { Text(prov.title) },
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (selectedProvider == HostingProvider.FREE_INSTANT) {
                Surface(
                    color = ext.success.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, ext.success.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = strings.freePublishNoTokenNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.success,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            } else {
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    label = { Text("${strings.tokenLabel} (${selectedProvider.title})") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("deploy_token_input"),
                )

                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val tokenHelpUrl = when (selectedProvider) {
                        HostingProvider.GITHUB_PAGES -> "https://github.com/settings/tokens/new?scopes=repo&description=WebForge"
                        HostingProvider.NETLIFY -> "https://app.netlify.com/user/applications#personal-access-tokens"
                        HostingProvider.VERCEL -> "https://vercel.com/account/tokens"
                        HostingProvider.CLOUDFLARE_PAGES -> "https://dash.cloudflare.com/profile/api-tokens"
                        HostingProvider.FIREBASE_HOSTING -> "https://console.firebase.google.com/"
                        HostingProvider.FREE_INSTANT -> ""
                    }
                    if (tokenHelpUrl.isNotEmpty()) {
                        TextButton(
                            onClick = { onOpenUrl(tokenHelpUrl) },
                            modifier = Modifier.testTag("get_token_browser_button"),
                        ) {
                            Icon(Icons.Rounded.OpenInBrowser, null, Modifier.size(16.dp), tint = ext.accent)
                            Spacer(Modifier.width(4.dp))
                            Text(if (isRtl) "احصل على التوكن" else "Get Token", color = ext.accent)
                        }
                    }
                    TextButton(
                        onClick = {
                            val clipText = clipboard.getText()?.text?.trim().orEmpty()
                            if (clipText.isNotEmpty()) {
                                token = clipText
                            }
                        },
                        modifier = Modifier.testTag("paste_token_clipboard_button"),
                    ) {
                        Icon(Icons.Rounded.ContentPaste, null, Modifier.size(16.dp), tint = ext.success)
                        Spacer(Modifier.width(4.dp))
                        Text(if (isRtl) "لصق من الحافظة" else "Paste from Clipboard", color = ext.success)
                    }
                }

                if (selectedProvider == HostingProvider.GITHUB_PAGES && token.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(bottom = 6.dp),
                    ) {
                        when {
                            isVerifyingGithub -> {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = ext.accent)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isRtl) "جاري التحقق من التوكن..." else "Verifying GitHub token...",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.accent,
                                )
                            }
                            githubTokenValid == true -> {
                                Text(
                                    text = if (isRtl) "التوكن صالح ✓ (${primaryParam})" else "Token valid ✓ (${primaryParam})",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = ext.success,
                                )
                            }
                            githubTokenValid == false -> {
                                Text(
                                    text = if (isRtl) "التوكن غير صالح" else "Invalid token",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                when (selectedProvider) {
                    HostingProvider.FREE_INSTANT -> Unit
                    HostingProvider.GITHUB_PAGES -> {
                        OutlinedTextField(
                            value = primaryParam,
                            onValueChange = { primaryParam = it },
                            label = { Text("GitHub Username / Owner") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = secondaryParam,
                            onValueChange = { secondaryParam = it },
                            label = { Text("Repository Name") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    HostingProvider.NETLIFY -> {
                        OutlinedTextField(
                            value = primaryParam,
                            onValueChange = { primaryParam = it },
                            label = { Text("Netlify Site ID (Optional — auto-created if empty)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    HostingProvider.VERCEL -> {
                        Text(
                            text = if (isRtl) "سيتم إنشاء نشر فوري على Vercel وتوليد رابط *.vercel.app" else "Deploys instantly to Vercel with a live *.vercel.app URL",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    HostingProvider.CLOUDFLARE_PAGES -> {
                        OutlinedTextField(
                            value = primaryParam,
                            onValueChange = { primaryParam = it },
                            label = { Text("Cloudflare Account ID") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    HostingProvider.FIREBASE_HOSTING -> {
                        OutlinedTextField(
                            value = primaryParam,
                            onValueChange = { primaryParam = it },
                            label = { Text("Firebase Hosting Site ID") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                    Checkbox(checked = saveTokenLocally, onCheckedChange = { saveTokenLocally = it })
                    Text(
                        text = if (isRtl) "حفظ التوكن محلياً للنشر السريع لاحقاً" else "Remember token locally for next deploy",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            // Custom Domain (CNAME) & DNS Guide
            TextButton(onClick = { showDnsGuide = !showDnsGuide }) {
                Icon(Icons.Rounded.Dns, null, Modifier.size(16.dp), tint = ext.accent)
                Spacer(Modifier.width(6.dp))
                Text(if (isRtl) "ربط دومين خاص (CNAME + DNS)" else "Custom Domain (CNAME & DNS Guide)", color = ext.accent)
            }
            AnimatedVisibility(visible = showDnsGuide) {
                Surface(
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        OutlinedTextField(
                            value = customDomain,
                            onValueChange = onCustomDomainChange,
                            label = { Text("Custom Domain (e.g. www.mysite.com)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = tokenVerifier.buildDnsGuide(customDomain, selectedProvider, isRtl),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val cnameHost = tokenVerifier.generateCnameContent(customDomain)
                        if (cnameHost.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "CNAME: $cnameHost",
                                style = TextStyle(fontFamily = MonoFontFamily, fontSize = 11.sp, color = ext.accent),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            when (deployState) {
                is DeployState.InProgress -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), color = ext.accent)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("${strings.deploying} (${deployState.stepLabel})")
                    }
                }
                is DeployState.Error -> {
                    Surface(
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(deployState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }
                is DeployState.Success -> {
                    Surface(
                        color = ext.success.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, ext.success),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.CheckCircle, null, tint = ext.success)
                                Spacer(Modifier.width(8.dp))
                                Text(strings.deploySuccessTitle, fontWeight = FontWeight.Bold, color = ext.success)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(deployState.url, style = TextStyle(fontFamily = MonoFontFamily, fontSize = 12.sp))
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { onCopyUrl(deployState.url) }) {
                                    Icon(Icons.Rounded.ContentCopy, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.copyUrl)
                                }
                                TextButton(onClick = { onOpenUrl(deployState.url) }) {
                                    Icon(Icons.Rounded.OpenInBrowser, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.openUrl)
                                }
                                TextButton(onClick = { onShowQr(deployState.url) }) { Text("QR") }
                            }
                            Spacer(Modifier.height(6.dp))
                            OutlinedGlowButton(
                                text = if (isRtl) "بناء APK مجاني عبر PWABuilder" else "Build Free APK via PWABuilder",
                                icon = Icons.Rounded.Android,
                                onClick = {
                                    val encoded = URLEncoder.encode(deployState.url, "UTF-8")
                                    onOpenUrl("https://www.pwabuilder.com/reportcard?site=$encoded")
                                },
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "pwabuilder_reportcard_button",
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }
                DeployState.Idle -> Unit
            }

            if (isOffline) {
                Text(strings.offlineDeployBlocked, style = MaterialTheme.typography.bodySmall, color = ext.warning)
                Spacer(modifier = Modifier.height(8.dp))
            }

            GradientButton(
                text = if (selectedProvider == HostingProvider.FREE_INSTANT) strings.freePublishButton else strings.deployNow,
                icon = Icons.Rounded.CloudUpload,
                enabled = !isOffline && deployState !is DeployState.InProgress,
                onClick = { onDeploy(selectedProvider, token, primaryParam, secondaryParam, saveTokenLocally) },
                modifier = Modifier.fillMaxWidth(),
                testTag = "deploy_now_button",
            )
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
fun AndroidConfigSheet(
    config: AppExportConfig,
    publishedUrl: String?,
    isBuildingApk: Boolean,
    isOffline: Boolean = false,
    isGeneratingIdentity: Boolean = false,
    isGeneratingAiIcon: Boolean = false,
    aiIdentitySuggestion: AiIdentitySuggestion? = null,
    keystoreInfo: CustomKeystoreManager.SavedKeystoreInfo = CustomKeystoreManager.SavedKeystoreInfo(),
    isRtl: Boolean,
    buildStatusMessage: String? = null,
    lastBuildError: String? = null,
    isExplainingBuildError: Boolean = false,
    globalMonetization: GlobalMonetizationConfig = GlobalMonetizationConfig(),
    onConfigChange: ((AppExportConfig) -> AppExportConfig) -> Unit,
    onAutoDetectIdentity: () -> Unit = {},
    onSuggestIdentityWithAi: () -> Unit = {},
    onGenerateAiIcon: () -> Unit = {},
    onPickCustomIcon: () -> Unit,
    onResetDefaultIcon: () -> Unit,
    onPickKeystoreFile: () -> Unit = {},
    onGenerateNewJks: (alias: String, cn: String, org: String, country: String, years: Int, storePass: String, keyPass: String) -> Unit = { _, _, _, _, _, _, _ -> },
    onToggleCustomSigning: (Boolean) -> Unit = {},
    onClearCustomKeystore: () -> Unit = {},
    onExportCustomJks: (saveToDevice: Boolean) -> Unit = {},
    onCopiedFeedback: () -> Unit = {},
    onStatusMessage: (String) -> Unit = {},
    onInjectWebAdIntoProject: (WebAdProvider, String) -> Unit = { _, _ -> },
    onSyncGlobalAds: () -> Unit = {},
    onSaveAdsToGlobal: () -> Unit = {},
    onExplainBuildError: (String) -> Unit = {},
    onClearBuildError: () -> Unit = {},
    onBuildDirectApk: (saveToDevice: Boolean) -> Unit,
    onExportAndroidProject: (saveToDevice: Boolean) -> Unit,
    onExportKeystoreGuide: (saveToDevice: Boolean) -> Unit,
    onPreviewAppShell: () -> Unit,
    onOpenStoreGuide: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val strings = LocalStrings.current
    val ext = LocalWebForgeColors.current
    val clipboard = LocalClipboardManager.current
    val colorPresets = listOf("#5B3DF5", "#00C6FF", "#0C0A20", "#34E0A1", "#FF5C7C", "#FFFFFF")
    val availablePermissions = listOf("INTERNET", "ACCESS_NETWORK_STATE", "CAMERA", "ACCESS_FINE_LOCATION", "RECORD_AUDIO", "POST_NOTIFICATIONS", "VIBRATE")
    var showAdvancedDeveloper by remember { mutableStateOf(false) }
    var showGenerateJksDialog by remember { mutableStateOf(false) }

    LockedModalBottomSheet(
        title = strings.androidConfigTitle,
        isRtl = isRtl,
        onDismiss = onDismiss,
        closeButtonTestTag = "android_config_back_btn",
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            Spacer(modifier = Modifier.height(4.dp))

            Surface(
                color = ext.success.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, ext.success.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = if (isRtl) {
                        "بناء وتوقيع ملف APK مباشرة من داخل التطبيق مجاناً 100% — بدون GitHub، بدون مفاتيح، وبدون أي توكن!"
                    } else {
                        "Builds and signs a real installable APK directly on-device — 100% free, no GitHub, no keys, no token!"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.success,
                    modifier = Modifier.padding(12.dp),
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // App Source Mode: HTML vs Website URL
            Text(strings.sourceModeLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = config.sourceMode == AppSourceMode.HTML,
                    onClick = { onConfigChange { it.copy(sourceMode = AppSourceMode.HTML) } },
                    label = { Text(strings.sourceHtmlMode) },
                    modifier = Modifier.testTag("android_source_html_chip"),
                )
                FilterChip(
                    selected = config.sourceMode == AppSourceMode.URL,
                    onClick = {
                        onConfigChange {
                            val defaultUrl = it.sourceUrl.ifBlank { publishedUrl.orEmpty() }
                            it.copy(sourceMode = AppSourceMode.URL, sourceUrl = defaultUrl)
                        }
                    },
                    label = { Text(strings.sourceUrlMode) },
                    modifier = Modifier.testTag("android_source_url_chip"),
                )
            }

            AnimatedVisibility(visible = config.sourceMode == AppSourceMode.URL) {
                Column {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = config.sourceUrl,
                        onValueChange = { v -> onConfigChange { it.copy(sourceUrl = v) } },
                        label = { Text(strings.sourceUrlInputLabel) },
                        leadingIcon = { Icon(Icons.Rounded.Link, null, tint = ext.accent) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("android_source_url_input"),
                    )
                    if (!publishedUrl.isNullOrBlank() && config.sourceUrl != publishedUrl) {
                        TextButton(onClick = { onConfigChange { it.copy(sourceUrl = publishedUrl) } }) {
                            Text(if (isRtl) "استخدام رابط الموقع المنشور ($publishedUrl)" else "Use published URL", color = ext.accent)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // App Icon Picker Row
            Text(strings.appIconLabel, style = MaterialTheme.typography.labelMedium)
            Spacer(modifier = Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                AppIconPreview(
                    customIconBase64 = config.customIconBase64,
                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (config.customIconBase64 == null) strings.defaultWebForgeIcon else strings.chooseCustomIcon,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = onPickCustomIcon) {
                            Icon(Icons.Rounded.PhotoLibrary, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.chooseCustomIcon)
                        }
                        TextButton(
                            onClick = onGenerateAiIcon,
                            enabled = !isOffline && !isGeneratingAiIcon,
                            modifier = Modifier.testTag("android_generate_ai_icon_btn"),
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(16.dp), tint = ext.accent)
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (isGeneratingAiIcon) (if (isRtl) "جاري الرسم..." else "Drawing...")
                                else (if (isRtl) "أيقونة بالذكاء ✨" else "AI Icon ✨"),
                                color = ext.accent,
                            )
                        }
                        if (config.customIconBase64 != null) {
                            TextButton(onClick = onResetDefaultIcon) {
                                Icon(Icons.Rounded.Restore, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.resetDefaultIcon)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Quick Auto-Detect + AI Suggest Name & Package Bar
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = false,
                    onClick = onAutoDetectIdentity,
                    leadingIcon = { Icon(Icons.Rounded.Radar, null, Modifier.size(16.dp), tint = ext.success) },
                    label = { Text(if (isRtl) "تعرّف تلقائي على الاسم والباكج" else "Auto-Detect Name & Package") },
                    modifier = Modifier.testTag("android_auto_detect_chip"),
                )
                FilterChip(
                    selected = false,
                    enabled = !isOffline && !isGeneratingIdentity,
                    onClick = onSuggestIdentityWithAi,
                    leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(16.dp), tint = ext.accent) },
                    label = {
                        Text(
                            if (isGeneratingIdentity) (if (isRtl) "جاري الاقتراح..." else "Suggesting...")
                            else (if (isRtl) "اقتراح اسم وPackage بـ AI ✨" else "AI Name & Package ✨"),
                        )
                    },
                    modifier = Modifier.testTag("android_ai_identity_chip"),
                )
            }

            if (aiIdentitySuggestion != null) {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    aiIdentitySuggestion.appNames.forEach { suggested ->
                        FilterChip(
                            selected = config.appName == suggested,
                            onClick = {
                                onConfigChange { c ->
                                    c.copy(
                                        appName = suggested,
                                        packageName = HtmlToolkit.normalizePackageName(
                                            "com.webforge.${HtmlToolkit.toSafePackageSegment(suggested)}",
                                        ),
                                        splashTitle = suggested,
                                    )
                                }
                            },
                            label = { Text(suggested) },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = config.appName,
                onValueChange = { v -> onConfigChange { it.copy(appName = v) } },
                label = { Text(strings.appDisplayNameLabel) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("android_app_name_input"),
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = config.packageName,
                onValueChange = { v -> onConfigChange { it.copy(packageName = v) } },
                label = { Text(strings.packageNameLabel) },
                trailingIcon = {
                    TextButton(
                        onClick = {
                            onConfigChange { c ->
                                c.copy(
                                    packageName = HtmlToolkit.normalizePackageName(
                                        "com.webforge.${HtmlToolkit.toSafePackageSegment(c.appName)}",
                                    ),
                                )
                            }
                        },
                    ) {
                        Text(if (isRtl) "تلقائي" else "Auto", color = ext.accent)
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("android_package_input"),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = config.versionName,
                    onValueChange = { v -> onConfigChange { it.copy(versionName = v) } },
                    label = { Text("Version Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = config.versionCode.toString(),
                    onValueChange = { v -> onConfigChange { it.copy(versionCode = v.toIntOrNull() ?: 1) } },
                    label = { Text("Code") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(0.7f),
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Splash Screen Studio Card
            Surface(
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, ext.cardBorder),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(strings.splashSectionTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = ext.accent)
                    ToggleLine(strings.splashEnabledLabel, config.splashEnabled) {
                        onConfigChange { c -> c.copy(splashEnabled = it) }
                    }
                    AnimatedVisibility(visible = config.splashEnabled) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = config.splashTitle.ifEmpty { config.appName },
                                onValueChange = { v -> onConfigChange { it.copy(splashTitle = v) } },
                                label = { Text(strings.splashTitleLabel) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = config.splashSubtitle,
                                onValueChange = { v -> onConfigChange { it.copy(splashSubtitle = v) } },
                                label = { Text(strings.splashSubtitleLabel) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(strings.splashDurationLabel, style = MaterialTheme.typography.labelSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(1000 to "1.0s", 1600 to "1.6s", 2500 to "2.5s").forEach { (ms, label) ->
                                    FilterChip(
                                        selected = config.splashDurationMs == ms,
                                        onClick = { onConfigChange { it.copy(splashDurationMs = ms) } },
                                        label = { Text(label) },
                                    )
                                }
                            }
                            Text(strings.splashBgColorLabel, style = MaterialTheme.typography.labelSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                colorPresets.forEach { hex ->
                                    val parsed = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(ext.glowBorder)
                                    val selected = config.splashBgColorHex.equals(hex, ignoreCase = true)
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(parsed)
                                            .border(if (selected) 3.dp else 1.dp, if (selected) ext.accent else ext.cardBorder, CircleShape)
                                            .clickable { onConfigChange { it.copy(splashBgColorHex = hex) } },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(strings.screenColorLabel, style = MaterialTheme.typography.labelMedium)
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                colorPresets.forEach { hex ->
                    val parsed = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(ext.glowBorder)
                    val selected = config.themeColorHex.equals(hex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(parsed)
                            .border(if (selected) 3.dp else 1.dp, if (selected) ext.accent else ext.cardBorder, CircleShape)
                            .clickable { onConfigChange { it.copy(themeColorHex = hex, statusBarColorHex = hex, navBarColorHex = hex) } },
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(strings.orientationLabel, style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(config.orientation == AppOrientation.AUTO, { onConfigChange { it.copy(orientation = AppOrientation.AUTO) } }, { Text(strings.orientationAuto) })
                FilterChip(config.orientation == AppOrientation.PORTRAIT, { onConfigChange { it.copy(orientation = AppOrientation.PORTRAIT) } }, { Text(strings.orientationPortrait) })
                FilterChip(config.orientation == AppOrientation.LANDSCAPE, { onConfigChange { it.copy(orientation = AppOrientation.LANDSCAPE) } }, { Text(strings.orientationLandscape) })
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (isRtl) "اتجاه واجهة الموقع والتطبيق (RTL / LTR)" else "App & Content Layout Direction (RTL / LTR)",
                style = MaterialTheme.typography.labelMedium,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = config.siteDir.isBlank(),
                    onClick = { onConfigChange { it.copy(siteDir = "") } },
                    label = { Text(if (isRtl) "تلقائي" else "Auto") },
                )
                FilterChip(
                    selected = config.siteDir.equals("rtl", ignoreCase = true),
                    onClick = { onConfigChange { it.copy(siteDir = "rtl", siteLang = it.siteLang.ifBlank { "ar" }) } },
                    label = { Text("RTL (العربية)") },
                )
                FilterChip(
                    selected = config.siteDir.equals("ltr", ignoreCase = true),
                    onClick = { onConfigChange { it.copy(siteDir = "ltr", siteLang = it.siteLang.ifBlank { "en" }) } },
                    label = { Text("LTR (English)") },
                )
            }

            // Rich Native WebToApp Behavior Toggles
            ToggleLine(if (isRtl) "وضع ملء الشاشة (Fullscreen)" else "Fullscreen Immersive Mode", config.fullscreen) {
                onConfigChange { c -> c.copy(fullscreen = it) }
            }
            ToggleLine(strings.bottomNavBarLabel, config.bottomNavBarEnabled) {
                onConfigChange { c -> c.copy(webToApp = c.webToApp.copy(bottomNavBarEnabled = it)) }
            }
            ToggleLine(strings.showFloatingBarLabel, config.showFloatingBar) {
                onConfigChange { c -> c.copy(showFloatingBar = it) }
            }
            ToggleLine(strings.showProgressBarLabel, config.showProgressBar) {
                onConfigChange { c -> c.copy(showProgressBar = it) }
            }
            ToggleLine(if (isRtl) "السحب للتحديث (Pull to Refresh)" else "Pull to Refresh", config.pullToRefresh) {
                onConfigChange { c -> c.copy(pullToRefresh = it) }
            }
            ToggleLine(strings.enableZoomLabel, config.enableZoom) {
                onConfigChange { c -> c.copy(enableZoom = it) }
            }
            ToggleLine(strings.desktopModeLabel, config.desktopMode) {
                onConfigChange { c -> c.copy(desktopMode = it) }
            }
            ToggleLine(if (isRtl) "إبقاء الشاشة مضاءة" else "Keep Screen On", config.keepScreenOn) {
                onConfigChange { c -> c.copy(keepScreenOn = it) }
            }
            ToggleLine(strings.openExternalLinksLabel, config.openExternalLinksInBrowser) {
                onConfigChange { c -> c.copy(openExternalLinksInBrowser = it) }
            }
            ToggleLine(strings.blockAdsTrackersLabel, config.blockAdsTrackers) {
                onConfigChange { c -> c.copy(webToApp = c.webToApp.copy(blockAdsTrackers = it)) }
            }
            ToggleLine(strings.preventScreenshotsLabel, config.preventScreenshots) {
                onConfigChange { c -> c.copy(webToApp = c.webToApp.copy(preventScreenshots = it)) }
            }
            ToggleLine(strings.exitDialogLabel, config.exitDialogEnabled) {
                onConfigChange { c -> c.copy(webToApp = c.webToApp.copy(exitDialogEnabled = it)) }
            }
            ToggleLine(
                if (isRtl) "قفل البصمة عند الفتح (Biometric)" else "Biometric Fingerprint Lock",
                config.biometricLockEnabled,
            ) {
                onConfigChange { c -> c.copy(webToApp = c.webToApp.copy(biometricLockEnabled = it)) }
            }
            ToggleLine(
                if (isRtl) "إشعارات محلية JS وجدولة يومية" else "Local Notifications & JS Bridge",
                config.localNotificationsEnabled,
            ) {
                onConfigChange { c ->
                    val nextPerms = if (it) c.permissions + "POST_NOTIFICATIONS" else c.permissions
                    c.copy(permissions = nextPerms, webToApp = c.webToApp.copy(localNotificationsEnabled = it))
                }
            }
            ToggleLine(
                if (isRtl) "استقبال المشاركات إلى التطبيق (Share Target)" else "Receive Shares (Android Share Target)",
                config.shareTargetEnabled,
            ) {
                onConfigChange { c -> c.copy(webToApp = c.webToApp.copy(shareTargetEnabled = it)) }
            }
            ToggleLine(
                if (isRtl) "طباعة وحفظ الصفحة كملف PDF" else "Print & Export Page to PDF",
                config.printPdfEnabled,
            ) {
                onConfigChange { c -> c.copy(webToApp = c.webToApp.copy(printPdfEnabled = it)) }
            }
            Text(
                text = strings.pdfViewerModeLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp, bottom = 4.dp),
            )
            val normPdfMode = when (config.pdfDefaultViewerMode.lowercase()) {
                "internal" -> "internal"
                "system", "ask" -> "ask"
                else -> "external"
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    "external" to strings.pdfModeExternalLabel,
                    "internal" to strings.pdfModeInternalLabel,
                    "ask" to strings.pdfModeAskLabel,
                ).forEach { (key, lbl) ->
                    FilterChip(
                        selected = normPdfMode == key,
                        onClick = {
                            onConfigChange { c -> c.copy(webToApp = c.webToApp.copy(pdfDefaultViewerMode = key)) }
                        },
                        label = { Text(lbl, maxLines = 1) },
                        modifier = Modifier.testTag("export_pdf_mode_$key"),
                    )
                }
            }
            ToggleLine(
                if (isRtl) "تفعيل كاش أوفلاين متقدم للعرض بدون إنترنت" else "Advanced Offline Page Cache",
                config.offlinePageCacheEnabled,
            ) {
                onConfigChange { c -> c.copy(webToApp = c.webToApp.copy(offlinePageCacheEnabled = it)) }
            }
            AnimatedVisibility(visible = config.offlinePageCacheEnabled) {
                OutlinedTextField(
                    value = config.customOfflineHtml,
                    onValueChange = { v -> onConfigChange { it.copy(webToApp = it.webToApp.copy(customOfflineHtml = v)) } },
                    label = { Text(if (isRtl) "شاشة أوفلاين مخصصة (HTML اختياري)" else "Custom Offline Fallback HTML (Optional)") },
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp).testTag("apk_custom_offline_html_input"),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // App Launch Password Lock Card
            Surface(
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, ext.cardBorder),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Lock, null, tint = ext.accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.appLockSectionTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = ext.accent)
                    }
                    ToggleLine(strings.appLockEnabledLabel, config.appLockEnabled) {
                        onConfigChange { c -> c.copy(webToApp = c.webToApp.copy(appLockEnabled = it)) }
                    }
                    AnimatedVisibility(visible = config.appLockEnabled) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = config.appLockTitle,
                                onValueChange = { v -> onConfigChange { it.copy(webToApp = it.webToApp.copy(appLockTitle = v)) } },
                                label = { Text(strings.appLockTitleLabel) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = config.appLockPassword,
                                onValueChange = { v -> onConfigChange { it.copy(webToApp = it.webToApp.copy(appLockPassword = v)) } },
                                label = { Text(strings.appLockPasswordLabel) },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().testTag("app_lock_password_input"),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val monetizationState = remember(config.ads, globalMonetization) {
                GlobalMonetizationConfig(
                    adsEnabled = config.ads.adsEnabled,
                    admobEnabled = config.ads.admobEnabled,
                    admobAppId = config.ads.admobAppId.ifBlank { globalMonetization.admobAppId },
                    admobBannerId = config.ads.admobBannerId.ifBlank { globalMonetization.admobBannerId },
                    admobInterstitialId = config.ads.admobInterstitialId.ifBlank { globalMonetization.admobInterstitialId },
                    admobRewardedId = config.ads.admobRewardedId.ifBlank { globalMonetization.admobRewardedId },
                    admobNativeId = config.ads.admobNativeId.ifBlank { globalMonetization.admobNativeId },
                    admobAppOpenId = config.ads.admobAppOpenId.ifBlank { globalMonetization.admobAppOpenId },
                    bannerEnabled = config.ads.bannerEnabled,
                    interstitialEnabled = config.ads.interstitialEnabled,
                    rewardedEnabled = config.ads.rewardedEnabled,
                    nativeEnabled = config.ads.nativeEnabled,
                    appOpenEnabled = config.ads.appOpenEnabled,
                    useTestAds = config.ads.useTestAds,
                    interstitialCooldownSec = config.ads.interstitialCooldownSec,
                    webAdsEnabled = config.ads.webAdsEnabled,
                    webAdProvider = WebAdProvider.fromKey(config.ads.webAdProvider),
                    webAdCode = config.ads.customHtmlAdScript,
                )
            }

            MonetizationStudioCard(
                config = monetizationState,
                isRtl = isRtl,
                onConfigChange = { next ->
                    onConfigChange { c ->
                        c.copy(
                            ads = c.ads.copy(
                                adsEnabled = next.adsEnabled,
                                admobEnabled = next.admobEnabled,
                                admobAppId = next.admobAppId,
                                admobBannerId = next.admobBannerId,
                                admobInterstitialId = next.admobInterstitialId,
                                admobRewardedId = next.admobRewardedId,
                                admobNativeId = next.admobNativeId,
                                admobAppOpenId = next.admobAppOpenId,
                                bannerEnabled = next.bannerEnabled,
                                interstitialEnabled = next.interstitialEnabled,
                                rewardedEnabled = next.rewardedEnabled,
                                nativeEnabled = next.nativeEnabled,
                                appOpenEnabled = next.appOpenEnabled,
                                useTestAds = next.useTestAds,
                                interstitialCooldownSec = next.interstitialCooldownSec,
                                webAdsEnabled = next.webAdsEnabled,
                                webAdProvider = next.webAdProvider.key,
                                customHtmlAdScript = next.webAdCode,
                                adPlacementBottomBanner = next.bannerEnabled,
                            ),
                        )
                    }
                },
                onStatusMessage = onStatusMessage,
                onInjectWebAdIntoProject = onInjectWebAdIntoProject,
                syncButtonLabel = if (isRtl) "مزامنة المعرفات من الإعدادات العامة ↻" else "Sync Ad IDs from Global Settings ↻",
                onSyncAction = onSyncGlobalAds,
            )

            AnimatedVisibility(visible = config.adsEnabled) {
                OutlinedButton(
                    onClick = onSaveAdsToGlobal,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                ) {
                    Text(
                        text = if (isRtl) "حفظ هذه المعرفات في إعدادات التطبيق العامة" else "Save These Ad IDs to App Settings",
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(if (isRtl) "سلوك زر الرجوع" else "Back Button Behavior", style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = config.backButtonBehavior == BackButtonBehavior.WEB_HISTORY,
                    onClick = { onConfigChange { it.copy(backButtonBehavior = BackButtonBehavior.WEB_HISTORY) } },
                    label = { Text("Web History") },
                )
                FilterChip(
                    selected = config.backButtonBehavior == BackButtonBehavior.CONFIRM_EXIT,
                    onClick = { onConfigChange { it.copy(backButtonBehavior = BackButtonBehavior.CONFIRM_EXIT) } },
                    label = { Text("Confirm Exit") },
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(if (isRtl) "صلاحيات الأندرويد" else "Android Permissions", style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                availablePermissions.forEach { perm ->
                    val checked = perm in config.permissions
                    FilterChip(
                        selected = checked,
                        onClick = {
                            onConfigChange { c ->
                                val next = if (checked) c.permissions - perm else c.permissions + perm
                                c.copy(permissions = next)
                            }
                        },
                        label = { Text(perm) },
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Signing Keystore (.jks/.p12) & SHA Fingerprints Card
            Surface(
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, ext.cardBorder),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.VerifiedUser, null, tint = ext.accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isRtl) "التوقيع الرقمي (.jks) وبصمات SHA" else "APK Signing Keystore (.jks) & SHA",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = ext.accent,
                        )
                    }

                    val activeCustom = keystoreInfo.useCustomSigning && keystoreInfo.hasCustomKeystore
                    val activeSha1 = if (activeCustom) keystoreInfo.sha1 else keystoreInfo.defaultSha1
                    val activeSha256 = if (activeCustom) keystoreInfo.sha256 else keystoreInfo.defaultSha256

                    Text(
                        text = if (activeCustom) {
                            if (isRtl) "المُفعّل الآن: مفتاحك المخصص (${keystoreInfo.alias})" else "Active Signer: Custom Keystore (${keystoreInfo.alias})"
                        } else {
                            if (isRtl) "المُفعّل الآن: مفتاح WebForge المدمج التلقائي" else "Active Signer: Default WebForge Embedded Keystore"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (activeCustom) ext.success else MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    if (keystoreInfo.hasCustomKeystore) {
                        ToggleLine(
                            label = if (isRtl) "استخدام المفتاح المخصص في البناء" else "Sign APK with Custom Keystore",
                            checked = keystoreInfo.useCustomSigning,
                            onCheckedChange = onToggleCustomSigning,
                        )
                    }

                    if (activeSha1.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("SHA-1", style = MaterialTheme.typography.labelSmall, color = ext.accent)
                                Text(
                                    text = activeSha1,
                                    style = TextStyle(fontFamily = MonoFontFamily, fontSize = 10.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                )
                            }
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(activeSha1))
                                    onCopiedFeedback()
                                },
                                modifier = Modifier.size(48.dp).testTag("copy_sha1_button"),
                            ) {
                                Icon(Icons.Rounded.ContentCopy, "Copy SHA-1", tint = ext.accent, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    if (activeSha256.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("SHA-256", style = MaterialTheme.typography.labelSmall, color = ext.accent)
                                Text(
                                    text = activeSha256,
                                    style = TextStyle(fontFamily = MonoFontFamily, fontSize = 10.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                )
                            }
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(activeSha256))
                                    onCopiedFeedback()
                                },
                                modifier = Modifier.size(48.dp).testTag("copy_sha256_button"),
                            ) {
                                Icon(Icons.Rounded.ContentCopy, "Copy SHA-256", tint = ext.accent, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = false,
                            onClick = onPickKeystoreFile,
                            leadingIcon = { Icon(Icons.Rounded.Key, null, Modifier.size(16.dp), tint = ext.accent) },
                            label = { Text(if (isRtl) "استيراد .jks/.p12" else "Import .jks/.p12") },
                            modifier = Modifier.testTag("import_keystore_chip"),
                        )
                        FilterChip(
                            selected = false,
                            onClick = { showGenerateJksDialog = true },
                            leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(16.dp), tint = ext.success) },
                            label = { Text(if (isRtl) "إنشاء .jks جديد" else "Create .jks") },
                            modifier = Modifier.testTag("create_keystore_chip"),
                        )
                        if (keystoreInfo.hasCustomKeystore) {
                            FilterChip(
                                selected = false,
                                onClick = { onExportCustomJks(true) },
                                leadingIcon = { Icon(Icons.Rounded.Download, null, Modifier.size(16.dp), tint = ext.accent) },
                                label = { Text(if (isRtl) "تنزيل .jks" else "Download .jks") },
                                modifier = Modifier.testTag("download_keystore_chip"),
                            )
                            FilterChip(
                                selected = false,
                                onClick = onClearCustomKeystore,
                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error) },
                                label = { Text(if (isRtl) "حذف المفتاح" else "Remove") },
                                modifier = Modifier.testTag("clear_keystore_chip"),
                            )
                        }
                    }
                }
            }

            // Primary Direct APK Build Action
            Spacer(modifier = Modifier.height(14.dp))
            AnimatedVisibility(visible = isBuildingApk) {
                Column(modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = ext.success)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = buildStatusMessage?.takeIf { it.isNotBlank() } ?: strings.buildingApkMsg,
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.success,
                    )
                }
            }

            if (!lastBuildError.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp).testTag("apk_build_error_card"),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.ErrorOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isRtl) "تعذر إكمال البناء" else "Build Failed",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error,
                            )
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = onClearBuildError) {
                                Text(if (isRtl) "إخفاء" else "Dismiss")
                            }
                        }
                        Text(
                            text = lastBuildError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                enabled = !isBuildingApk,
                                onClick = { onBuildDirectApk(true) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(if (isRtl) "إعادة المحاولة" else "Retry Build")
                            }
                            OutlinedButton(
                                enabled = !isExplainingBuildError && !isOffline,
                                onClick = { onExplainBuildError(lastBuildError) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).testTag("explain_build_error_ai_btn"),
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    if (isExplainingBuildError) {
                                        if (isRtl) "جاري التحليل..." else "Analyzing..."
                                    } else {
                                        if (isRtl) "شرح بالذكاء ✨" else "Explain w/ AI ✨"
                                    },
                                )
                            }
                        }
                    }
                }
            }

            GradientButton(
                text = strings.buildDirectApkBtn,
                icon = Icons.Rounded.Build,
                brush = MintCtaBrush,
                contentColor = Color(0xFF0C0A20),
                enabled = !isBuildingApk,
                onClick = { onBuildDirectApk(true) },
                modifier = Modifier.fillMaxWidth(),
                testTag = "build_direct_apk_button",
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedGlowButton(
                    text = strings.shareApkBtn,
                    icon = Icons.Rounded.Share,
                    onClick = { if (!isBuildingApk) onBuildDirectApk(false) },
                    modifier = Modifier.weight(1f),
                    testTag = "share_direct_apk_button",
                )
                OutlinedGlowButton(
                    text = strings.previewAppShell,
                    icon = Icons.Rounded.PhoneAndroid,
                    onClick = onPreviewAppShell,
                    modifier = Modifier.weight(1f),
                    testTag = "preview_app_shell_button",
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            GradientButton(
                text = strings.exportAabProjectBtn,
                icon = Icons.Rounded.Android,
                onClick = { onExportAndroidProject(true) },
                modifier = Modifier.fillMaxWidth(),
                testTag = "export_aab_project_button",
            )
            Spacer(modifier = Modifier.height(6.dp))
            TextButton(onClick = onOpenStoreGuide, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Storefront, null, Modifier.size(16.dp), tint = ext.accent)
                Spacer(Modifier.width(6.dp))
                Text(strings.freeStorePublishBtn, color = ext.accent)
            }

            // Collapsible Advanced / Source Export Options
            Spacer(modifier = Modifier.height(4.dp))
            TextButton(onClick = { showAdvancedDeveloper = !showAdvancedDeveloper }) {
                Icon(if (showAdvancedDeveloper) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, Modifier.size(18.dp), tint = ext.accent)
                Spacer(Modifier.width(6.dp))
                Text(if (isRtl) "خيارات متقدمة (Deep Link / TWA / User-Agent / About)" else "Advanced Options (Deep Link / TWA / User-Agent)", color = ext.accent)
            }

            AnimatedVisibility(visible = showAdvancedDeveloper) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = config.deepLinkScheme,
                        onValueChange = { v -> onConfigChange { it.copy(webToApp = it.webToApp.copy(deepLinkScheme = v)) } },
                        label = { Text("Deep Link Scheme (e.g. myapp)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = config.aboutAppText,
                        onValueChange = { v -> onConfigChange { it.copy(webToApp = it.webToApp.copy(aboutAppText = v)) } },
                        label = { Text(if (isRtl) "نص نافذة حول التطبيق (About)" else "About App Dialog Text") },
                        maxLines = 2,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = config.customUserAgent,
                        onValueChange = { v -> onConfigChange { it.copy(customUserAgent = v) } },
                        label = { Text("Custom User-Agent (Optional)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = config.twaHost,
                        onValueChange = { v -> onConfigChange { it.copy(twaHost = v) } },
                        label = { Text("TWA Domain Host (Optional, for assetlinks.json)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = config.twaSha256,
                        onValueChange = { v -> onConfigChange { it.copy(twaSha256 = v) } },
                        label = { Text("TWA Signing SHA-256 Fingerprint") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedGlowButton(
                            text = strings.shareZip,
                            icon = Icons.Rounded.Share,
                            onClick = { onExportAndroidProject(false) },
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedGlowButton(
                            text = "Keystore Guide",
                            icon = Icons.Rounded.Key,
                            onClick = { onExportKeystoreGuide(true) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showGenerateJksDialog) {
        GenerateJksDialog(
            defaultName = config.appName.ifBlank { "WebForge Developer" },
            isRtl = isRtl,
            onConfirm = { alias, cn, org, country, years, storePass, keyPass ->
                showGenerateJksDialog = false
                onGenerateNewJks(alias, cn, org, country, years, storePass, keyPass)
            },
            onDismiss = { showGenerateJksDialog = false },
        )
    }
}

@Composable
private fun GenerateJksDialog(
    defaultName: String,
    isRtl: Boolean,
    onConfirm: (alias: String, cn: String, org: String, country: String, years: Int, storePass: String, keyPass: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val ext = LocalWebForgeColors.current
    var alias by remember { mutableStateOf("release") }
    var commonName by remember { mutableStateOf(defaultName) }
    var organization by remember { mutableStateOf("WebForge Studio") }
    var country by remember { mutableStateOf("US") }
    var yearsText by remember { mutableStateOf("25") }
    var storePassword by remember { mutableStateOf("") }
    var keyPassword by remember { mutableStateOf("") }

    val valid = alias.isNotBlank() && storePassword.length >= 6 && (keyPassword.isEmpty() || keyPassword.length >= 6)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = if (isRtl) "إنشاء ملف توقيع .jks جديد" else "Create New Signing Keystore (.jks)",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = alias,
                    onValueChange = { alias = it },
                    label = { Text(if (isRtl) "الاسم المستعار (Key Alias)" else "Key Alias") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("jks_alias_input"),
                )
                OutlinedTextField(
                    value = storePassword,
                    onValueChange = { storePassword = it },
                    label = { Text(if (isRtl) "كلمة مرور المتجر (6+ أحرف)" else "Store Password (6+ chars)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("jks_store_pass_input"),
                )
                OutlinedTextField(
                    value = keyPassword,
                    onValueChange = { keyPassword = it },
                    label = { Text(if (isRtl) "كلمة مرور المفتاح (اتركه فارغاً للتطابق)" else "Key Password (blank = same)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = commonName,
                    onValueChange = { commonName = it },
                    label = { Text(if (isRtl) "اسم المطور / المؤسسة (CN)" else "Common Name (CN)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = organization,
                        onValueChange = { organization = it },
                        label = { Text("Org (O)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1.4f),
                    )
                    OutlinedTextField(
                        value = country,
                        onValueChange = { country = it.take(2).uppercase() },
                        label = { Text("C") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(0.6f),
                    )
                    OutlinedTextField(
                        value = yearsText,
                        onValueChange = { yearsText = it.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text(if (isRtl) "سنوات" else "Yrs") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(0.7f),
                    )
                }
                if (storePassword.isNotEmpty() && storePassword.length < 6) {
                    Text(
                        text = if (isRtl) "كلمة المرور يجب أن تكون 6 أحرف على الأقل" else "Password must be at least 6 characters",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    val yrs = (yearsText.toIntOrNull() ?: 25).coerceIn(1, 50)
                    onConfirm(alias.trim(), commonName.trim(), organization.trim(), country.trim(), yrs, storePassword, keyPassword.ifEmpty { storePassword })
                },
                modifier = Modifier.testTag("jks_create_confirm_btn"),
            ) {
                Text(if (isRtl) "إنشاء وحفظ" else "Create & Save", color = ext.success, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isRtl) "إلغاء" else "Cancel")
            }
        },
    )
}

@Composable
private fun ToggleLine(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f).padding(end = 8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
