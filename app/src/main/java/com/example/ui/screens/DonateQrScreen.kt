package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BundledLibrary
import com.example.ui.theme.LocalEInkTone
import kotlinx.coroutines.launch

@Composable
fun DonateQrScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val tone = LocalEInkTone.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun copyToClipboard(label: String, text: String, notice: String) {
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        manager?.setPrimaryClip(ClipData.newPlainText(label, text))
        scope.launch {
            snackbarHostState.showSnackbar(notice)
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = tone.paperBase,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = tone.inkPrimary,
                    contentColor = tone.paperBase
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("bank_qr_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Quay lại thư viện",
                        tint = tone.inkPrimary
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Ủng hộ qua QR ngân hàng",
                        style = MaterialTheme.typography.titleLarge,
                        color = tone.inkPrimary
                    )
                    Text(
                        text = "${BundledLibrary.BANK_NAME} • VietQR / Napas 247",
                        style = MaterialTheme.typography.bodySmall,
                        color = tone.inkSecondary
                    )
                }
            }
            HorizontalDivider(color = tone.hairline)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 16.dp)
                    .widthIn(max = 520.dp)
                    .align(Alignment.CenterHorizontally),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Intentionally keep QR image crisp without E-Ink shader/grain overlay
                // so banking apps scan it accurately every time.
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = tone.surfaceElevated,
                    border = BorderStroke(1.dp, tone.hairline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bank_qr_image_card")
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_bank_qr_vib),
                        contentDescription = "Mã QR chuyển khoản ngân hàng ${BundledLibrary.BANK_NAME} - ${BundledLibrary.BANK_ACCOUNT_HOLDER} - ${BundledLibrary.BANK_ACCOUNT_NUMBER}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.75f)
                            .clip(RoundedCornerShape(10.dp))
                    )
                }

                // Bank account summary
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = tone.surfaceElevated,
                    border = BorderStroke(1.dp, tone.hairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AccountBalance,
                                contentDescription = null,
                                tint = tone.inkSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Thông tin chuyển khoản",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = tone.inkPrimary
                            )
                        }
                        HorizontalDivider(color = tone.hairline)
                        InfoLine(label = "Ngân hàng", value = BundledLibrary.BANK_NAME)
                        InfoLine(label = "Chủ tài khoản", value = BundledLibrary.BANK_ACCOUNT_HOLDER)
                        InfoLine(label = "Số tài khoản", value = BundledLibrary.BANK_ACCOUNT_NUMBER)

                        Spacer(modifier = Modifier.height(2.dp))
                        OutlinedButton(
                            onClick = {
                                copyToClipboard(
                                    label = "Số tài khoản VIB",
                                    text = BundledLibrary.BANK_ACCOUNT_NUMBER,
                                    notice = "Đã sao chép số tài khoản ${BundledLibrary.BANK_ACCOUNT_NUMBER}"
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("copy_bank_account_button"),
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, tone.inkPrimary),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = tone.inkPrimary)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Sao chép số tài khoản")
                        }
                    }
                }

                // PayPal alternative card
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = tone.surfaceElevated,
                    border = BorderStroke(1.dp, tone.hairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Payments,
                                contentDescription = null,
                                tint = tone.inkSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Donate via PayPal",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = tone.inkPrimary
                            )
                        }
                        Text(
                            text = BundledLibrary.PAYPAL_DONATE_EMAIL,
                            style = MaterialTheme.typography.bodyMedium,
                            color = tone.inkSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    copyToClipboard(
                                        label = "PayPal Email",
                                        text = BundledLibrary.PAYPAL_DONATE_EMAIL,
                                        notice = "Đã sao chép ${BundledLibrary.PAYPAL_DONATE_EMAIL}"
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("qr_copy_paypal_button"),
                                shape = RoundedCornerShape(4.dp),
                                border = BorderStroke(1.dp, tone.hairline),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = tone.inkPrimary)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Sao chép")
                            }
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        val intent = Intent(
                                            Intent.ACTION_VIEW,
                                            Uri.parse(BundledLibrary.PAYPAL_DONATE_URL)
                                        )
                                        context.startActivity(intent)
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("qr_open_paypal_button"),
                                shape = RoundedCornerShape(4.dp),
                                border = BorderStroke(1.dp, tone.inkPrimary),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = tone.inkPrimary)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Mở PayPal")
                            }
                        }
                    }
                }

                Text(
                    text = "Cảm ơn bạn đã ủng hộ Moon-Ink. Mọi đóng góp đều hoàn toàn tự nguyện.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tone.inkSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(tone.paperBase)
                        .padding(vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    val tone = LocalEInkTone.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = tone.inkSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = tone.inkPrimary
        )
    }
}
