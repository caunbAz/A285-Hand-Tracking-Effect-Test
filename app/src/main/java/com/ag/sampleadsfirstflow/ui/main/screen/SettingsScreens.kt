package com.ag.sampleadsfirstflow.ui.main.screen

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.net.toUri
import com.ads.control.admob.AppOpenManager
import com.ag.sampleadsfirstflow.R
import com.ag.sampleadsfirstflow.ui.main.component.AppBar
import com.ag.sampleadsfirstflow.ui.main.component.AppButton
import com.ag.sampleadsfirstflow.ui.main.component.AppColors
import com.ag.sampleadsfirstflow.ui.main.component.AppText
import com.ag.sampleadsfirstflow.ui.main.component.Screen
import com.ag.sampleadsfirstflow.utils.Language

@Composable
fun SettingsScreen(onBack: () -> Unit, onLanguage: () -> Unit) {
    val context = LocalContext.current
    var rating by remember { mutableStateOf(false) }
    if (rating) RateDialog { rating = false }
    Screen {
        AppBar(stringResource(R.string.settings), onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SettingsRow(R.drawable.ic_language, R.string.language, onLanguage)
            SettingsRow(R.drawable.ic_rate, R.string.rate_app) { rating = true }
            SettingsRow(R.drawable.ic_share_app, R.string.share_app) {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, storeUrl(context))
                context.leaveApp(Intent.createChooser(send, null))
            }
            SettingsRow(R.drawable.ic_privacy, R.string.privacy_policy) { context.openLink(R.string.privacy_policy_url) }
            SettingsRow(R.drawable.ic_term, R.string.term_of_service) { context.openLink(R.string.term_of_service_url) }
        }
    }
}

private fun storeUrl(context: Context) = "https://play.google.com/store/apps/details?id=${context.packageName}"

private fun Context.openLink(url: Int) {
    val address = getString(url)
    if (address.isEmpty()) Toast.makeText(this, R.string.link_not_ready, Toast.LENGTH_SHORT).show()
    else leaveApp(Intent(Intent.ACTION_VIEW, address.toUri()))
}

private fun Context.leaveApp(intent: Intent) {
    AppOpenManager.getInstance().disableAdResumeByClickAction()
    runCatching { startActivity(intent) }
}

@Composable
private fun SettingsRow(@DrawableRes icon: Int, label: Int, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).clip(shape).background(Color(0x292EC4F0)).border(1.dp, Color(0x99E9F9FE), shape)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(painterResource(icon), null, Modifier.size(28.dp), tint = Color.Unspecified)
        Text(stringResource(label), Modifier.weight(1f), style = AppText.Heading)
    }
}

@Composable
private fun RateDialog(onClose: () -> Unit) = Dialog(onClose) {
    val context = LocalContext.current
    var stars by rememberSaveable { mutableIntStateOf(0) }
    val bad = stars in 1..3
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(Color.Black).border(1.dp, AppColors.Border, shape).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.align(Alignment.End).size(40.dp).clip(CircleShape).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_close), stringResource(R.string.close), Modifier.size(22.dp), tint = Color.White)
        }
        Image(painterResource(if (bad) R.drawable.img_rate_bad else R.drawable.img_rate_good), null, Modifier.size(72.dp))
        Text(stringResource(if (bad) R.string.rate_bad_title else R.string.rate_thanks_title), style = AppText.Title, textAlign = TextAlign.Center)
        Text(stringResource(if (bad) R.string.rate_bad_message else R.string.rate_thanks_message), style = AppText.Small, textAlign = TextAlign.Center)
        Row {
            (1..5).forEach { star ->
                val label = stringResource(R.string.star_count, star)
                Box(Modifier.size(48.dp).clip(CircleShape).semantics { contentDescription = label }.clickable { stars = star }, contentAlignment = Alignment.Center) {
                    Text("★", fontSize = 34.sp, color = if (star <= stars) Color(0xFFFBBF24) else Color(0xFF454C59))
                }
            }
        }
        Text(stringResource(R.string.rate_best), style = AppText.Caption, color = Color(0xFFFBBF24))
        AppButton(stringResource(R.string.rate_us), {
            onClose()
            // Every rating leads to the store: showing it only to happy users breaks the Play policy.
            context.leaveApp(Intent(Intent.ACTION_VIEW, storeUrl(context).toUri()))
        }, Modifier.fillMaxWidth(), enabled = stars > 0)
    }
}

@Composable
fun LanguageScreen(current: String, onBack: () -> Unit, onSelected: (String) -> Unit) {
    var selected by rememberSaveable { mutableStateOf(current) }
    Screen {
        AppBar(stringResource(R.string.language), onBack) {
            AppButton(stringResource(R.string.done), { if (selected == current) onBack() else onSelected(selected) }, height = 40.dp)
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(Language.listLanguage, key = { it.code }) { item ->
                val chosen = item.code == selected
                val shape = RoundedCornerShape(12.dp)
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(shape).background(if (chosen) Color(0x292EC4F0) else AppColors.Panel)
                        .border(1.dp, if (chosen) AppColors.Accent else AppColors.Border, shape).clickable(role = Role.RadioButton) { selected = item.code }.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Image(painterResource(item.flagId), null, Modifier.size(28.dp))
                    Text(item.name, Modifier.weight(1f), style = AppText.Body)
                    if (chosen) Icon(painterResource(R.drawable.ic_check), null, Modifier.size(22.dp), tint = AppColors.Accent)
                }
            }
        }
    }
}
