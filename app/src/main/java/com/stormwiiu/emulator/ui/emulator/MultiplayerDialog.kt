package com.stormwiiu.emulator.ui.emulator

import com.stormwiiu.emulator.netplay.UnifiedNetplay4ModeSection
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.stormwiiu.emulator.R
import com.stormwiiu.emulator.data.GbcaPrefs
import com.stormwiiu.emulator.ui.common.StormBottomBackBar
import com.stormwiiu.emulator.ui.common.StormDialogImmersiveEffect
import com.stormwiiu.emulator.ui.common.StormDsDialogScaffold
import com.stormwiiu.emulator.ui.common.StormDsSwitch
import com.stormwiiu.emulator.ui.common.stormHorizontalSafePadding
import com.stormwiiu.emulator.ui.common.stormTopSystemBarPadding
import com.stormwiiu.emulator.ui.theme.SpaceGrotesk
import com.stormwiiu.emulator.ui.theme.WatermelonMono
import com.stormwiiu.emulator.ui.theme.watermelon

data class LinkStatusInfo(
    val active: Boolean = false,
    val playerCount: Int = 2,
    val statusText: String = "",
)

fun parseLinkStatus(raw: String): LinkStatusInfo {
    val clean = raw.trim()
    return LinkStatusInfo(active = clean.isNotEmpty(), playerCount = 2, statusText = clean)
}

@Composable
fun MultiplayerHubOverlay(
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        StormDialogImmersiveEffect()
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = colors.bg,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.bg)
                        .stormTopSystemBarPadding()
                        .stormHorizontalSafePadding(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(colors.greenDim)
                                .border(1.dp, colors.green.copy(alpha = 0.5f), RoundedCornerShape(11.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Groups,
                                contentDescription = null,
                                tint = colors.green,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.mp_title),
                                color = colors.text,
                                fontFamily = SpaceGrotesk,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(R.string.set_multiplayer_summary),
                                color = colors.text3,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .stormHorizontalSafePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    MultiplayerPanelContent(nativeHandle = 0L)
                }

                StormBottomBackBar(onBack = onDismiss)
            }
        }
    }
}

@Composable
fun MultiplayerPanelContent(
    @Suppress("UNUSED_PARAMETER") nativeHandle: Long = 0L,
    romTitle: String? = null,
    onConfigChanged: (() -> Unit)? = null,
) {
    val colors = watermelon
    val accent = colors.green
    val context = androidx.compose.ui.platform.LocalContext.current

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        UnifiedNetplay4ModeSection(nativeHandle = nativeHandle, romTitle = romTitle)

        // PC <-> Mobile STORM DRC Bridge Companion Launcher
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surface2)
                .border(1.dp, Color(0xFF009AC7).copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                .clickable {
                    context.startActivity(
                        android.content.Intent(
                            context,
                            com.stormwiiu.emulator.ui.companion.DrcCompanionClientActivity::class.java,
                        ),
                    )
                }
                .padding(14.dp),
        ) {
            Icon(Icons.Filled.SportsEsports, contentDescription = null, tint = Color(0xFF009AC7), modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.drc_companion_connect_btn),
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                )
                Text(
                    text = stringResource(R.string.drc_companion_connect_sub),
                    color = colors.text2,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun MultiplayerDialog(
    nativeHandle: Long,
    romTitle: String? = null,
    onConfigChanged: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.mp_title),
        subtitle = romTitle ?: stringResource(R.string.set_multiplayer_summary),
        icon = Icons.Filled.Wifi,
        maxWidth = 760.dp,
        maxHeightFraction = 0.85f,
        showBottomBackButton = true,
    ) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            MultiplayerPanelContent(
                nativeHandle = nativeHandle,
                romTitle = romTitle,
                onConfigChanged = onConfigChanged,
            )
        }
    }
}
