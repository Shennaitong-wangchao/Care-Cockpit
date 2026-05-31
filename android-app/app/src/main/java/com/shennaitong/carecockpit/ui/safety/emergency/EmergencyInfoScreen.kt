package com.shennaitong.carecockpit.ui.safety.emergency

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shennaitong.carecockpit.ui.components.SafetyBanner
import com.shennaitong.carecockpit.ui.components.SafetyBannerStyle

/**
 * 离线急救信息卡编辑页（服务 D6）。病史 / 过敏 / 当前用药 / 紧急联系人，完全本地。
 * 顶部「保存」写回；返回前自动保存。对应 iOS EmergencyInfoCard 编辑表单。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmergencyInfoScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: EmergencyInfoViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("急救信息") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    TextButton(onClick = {
                        viewModel.save()
                        onBack()
                    }) { Text("保存") }
                }
            )
        }
    ) { padding ->
        EmergencyInfoContent(
            state = state,
            onMedicalHistoryChange = viewModel::onMedicalHistoryChange,
            onAllergiesChange = viewModel::onAllergiesChange,
            onCurrentMedicationsChange = viewModel::onCurrentMedicationsChange,
            onEmergencyContactNameChange = viewModel::onEmergencyContactNameChange,
            onEmergencyContactPhoneChange = viewModel::onEmergencyContactPhoneChange,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        )
    }
}

@Composable
fun EmergencyInfoContent(
    state: EmergencyInfoUiState,
    onMedicalHistoryChange: (String) -> Unit,
    onAllergiesChange: (String) -> Unit,
    onCurrentMedicationsChange: (String) -> Unit,
    onEmergencyContactNameChange: (String) -> Unit,
    onEmergencyContactPhoneChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val card = state.card
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SafetyBanner(
            text = "这是你自己填的应急信息，存在本机、危机时离线也能看。它不是医疗诊断或治疗建议。",
            style = SafetyBannerStyle.NOTICE
        )

        OutlinedTextField(
            value = card.medicalHistory,
            onValueChange = onMedicalHistoryChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("病史") },
            minLines = 2,
            maxLines = 5
        )
        OutlinedTextField(
            value = card.allergies,
            onValueChange = onAllergiesChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("过敏") },
            minLines = 2,
            maxLines = 4
        )
        OutlinedTextField(
            value = card.currentMedications,
            onValueChange = onCurrentMedicationsChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("当前用药") },
            minLines = 2,
            maxLines = 5
        )
        OutlinedTextField(
            value = card.emergencyContactName,
            onValueChange = onEmergencyContactNameChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("紧急联系人姓名") },
            singleLine = true
        )
        OutlinedTextField(
            value = card.emergencyContactPhone,
            onValueChange = onEmergencyContactPhoneChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("紧急联系人电话") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true
        )

        Text(
            text = "急救信息只保存在这台设备上，不会联网上传。分享前请确认对方可信。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 24.dp)
        )
    }
}
