package io.github.agaruppa.minisphoto.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.agaruppa.minisphoto.BuildConfig
import io.github.agaruppa.minisphoto.R

@Composable
fun AboutScreen(
    padding: PaddingValues = PaddingValues(0.dp),
    onBack: () -> Unit,
) {
    val context = LocalContext.current

    fun openUrl(url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }.onFailure {
            Toast.makeText(context, url, Toast.LENGTH_SHORT).show()
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            SettingsTopBar(
                title = stringResource(R.string.section_about),
                onBack = onBack,
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                item(key = "about_header") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(88.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            MaterialTheme.colorScheme.primary,
                                            MaterialTheme.colorScheme.secondary,
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                painter = painterResource(id = R.mipmap.ic_launcher_foreground),
                                contentDescription = stringResource(R.string.app_name),
                                modifier = Modifier.size(72.dp),
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(
                                R.string.version_format,
                                BuildConfig.VERSION_NAME,
                                BuildConfig.VERSION_CODE,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = stringResource(R.string.app_description),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }

                item(key = "about_project_header") {
                    SectionHeader(stringResource(R.string.about_developer_project))
                }

                item(key = "about_links") {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SettingsAction(
                            title = stringResource(R.string.about_source_label),
                            value = stringResource(R.string.about_source_url),
                            onClick = { openUrl("https://github.com/agaruppa/minis-photo") },
                        )
                        SettingsAction(
                            title = stringResource(R.string.about_issues_label),
                            value = stringResource(R.string.about_issues_url),
                            onClick = { openUrl("https://github.com/agaruppa/minis-photo/issues") },
                        )
                        SettingsAction(
                            title = stringResource(R.string.about_fdroid_label),
                            value = stringResource(R.string.about_fdroid_url),
                            onClick = { openUrl("https://agaruppa.github.io/fdroid/repo") },
                        )
                        SettingsAction(
                            title = stringResource(R.string.about_license_label),
                            value = stringResource(R.string.about_license_name),
                            subtitle = "Based on Iris Gallery by Mohamad Oday (Apache-2.0, see NOTICE)",
                            onClick = { openUrl("https://github.com/agaruppa/minis-photo/blob/minis/NOTICE") },
                        )
                    }
                }

                item(key = "about_info_header") {
                    SectionHeader(stringResource(R.string.about_general_info))
                }

                item(key = "about_info_items") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        AppInfoItem(
                            stringResource(R.string.about_arch_title),
                            stringResource(R.string.about_arch_desc),
                        )
                        AppInfoItem(
                            stringResource(R.string.about_ui_title),
                            stringResource(R.string.about_ui_desc),
                        )
                        AppInfoItem(
                            stringResource(R.string.about_img_engine_title),
                            stringResource(R.string.about_img_engine_desc),
                        )
                        AppInfoItem(
                            stringResource(R.string.about_vid_engine_title),
                            stringResource(R.string.about_vid_engine_desc),
                        )
                        AppInfoItem(
                            stringResource(R.string.about_features_title),
                            stringResource(R.string.about_features_desc),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppInfoItem(title: String, description: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
