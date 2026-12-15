package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Upgrade
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MASTER_ADMIN_EMAIL
import com.example.data.StudioUser
import com.example.data.UserRole
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.LoadingStateBox
import com.example.ui.components.StatusPill
import com.example.ui.components.TreinandoBemScreenHeader
import com.example.ui.theme.AmberKinetic
import com.example.ui.theme.CobaltAccent
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.viewmodel.UiState

@Composable
fun UsersScreen(
    usersState: UiState<List<StudioUser>>,
    currentEmail: String,
    workspaceOwnerUid: String,
    previewRole: UserRole?,
    onSelectPreviewRole: (UserRole?) -> Unit,
    onSaveUser: (StudioUser) -> Unit,
    onDeleteUser: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showFormDialog by remember { mutableStateOf(false) }
    var editingUser by remember { mutableStateOf<StudioUser?>(null) }
    var selectedRoleFilter by remember { mutableStateOf<UserRole?>(null) }
    var onlyNewRegistrations by remember { mutableStateOf(false) }

    val users = (usersState as? UiState.Success)?.data.orEmpty()
    val isNewRegistration: (StudioUser) -> Boolean = remember(workspaceOwnerUid) {
        { user ->
            !user.email.equals(MASTER_ADMIN_EMAIL, ignoreCase = true) &&
                user.studioOwnerUid != workspaceOwnerUid
        }
    }
    val newRegistrationsCount = remember(users, workspaceOwnerUid) {
        users.count { isNewRegistration(it) }
    }
    val filteredUsers = remember(users, selectedRoleFilter, onlyNewRegistrations, workspaceOwnerUid) {
        val baseList = when {
            onlyNewRegistrations -> users.filter { isNewRegistration(it) }
            selectedRoleFilter == null -> users
            else -> users.filter { it.role == selectedRoleFilter?.name }
        }
        baseList.sortedByDescending { isNewRegistration(it) }
    }

    Scaffold(
        modifier = modifier,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingUser = null
                    showFormDialog = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_studio_user_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Adicionar usuário")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("users_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar ao painel")
                    }
                    TreinandoBemScreenHeader(
                        title = "Perfis & Acessos",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Card do Administrador Principal Permanente
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = EmeraldPrimary.copy(alpha = 0.12f)),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = null,
                            tint = EmeraldPrimary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Administrador Principal Permanente",
                                style = MaterialTheme.typography.labelLarge,
                                color = EmeraldPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = MASTER_ADMIN_EMAIL,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (currentEmail.equals(MASTER_ADMIN_EMAIL, ignoreCase = true)) {
                                    "Sessão ativa com acesso irrestrito e protegido contra remoção."
                                } else {
                                    "Conta principal configurada com acesso total permanente."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Simulação ao vivo dos 4 perfis para o Admin Total testar imediatamente
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Preview,
                                contentDescription = null,
                                tint = CobaltAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Simular Visão do Aplicativo",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Teste em tempo real como cada tipo de usuário visualiza o menu, o financeiro, os alunos e a agenda.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            UserRole.entries.forEach { role ->
                                val activeRole = previewRole ?: UserRole.ADMIN_TOTAL
                                val isSelected = activeRole == role
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        onSelectPreviewRole(
                                            if (role == UserRole.ADMIN_TOTAL) null else role
                                        )
                                    },
                                    leadingIcon = if (isSelected) {
                                        { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    } else null,
                                    label = { Text(role.shortLabel) },
                                    modifier = Modifier.testTag("preview_role_${role.name}")
                                )
                            }
                        }
                    }
                }
            }

            // Resumo dos 4 tipos de usuário
            item {
                Text(
                    text = "Níveis de Permissão Configurados",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    UserRole.entries.forEach { role ->
                        RoleCapabilityCard(role = role)
                    }
                }
            }

            // Filtro e lista de usuários cadastrados
            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Usuários & Novos Cadastros (${users.size})",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    FilterChip(
                        selected = !onlyNewRegistrations && selectedRoleFilter == null,
                        onClick = {
                            onlyNewRegistrations = false
                            selectedRoleFilter = null
                        },
                        label = { Text("Todos (${users.size})") }
                    )
                    if (newRegistrationsCount > 0) {
                        FilterChip(
                            selected = onlyNewRegistrations,
                            onClick = {
                                onlyNewRegistrations = !onlyNewRegistrations
                                if (onlyNewRegistrations) selectedRoleFilter = null
                            },
                            label = { Text("Novos ($newRegistrationsCount)") },
                            modifier = Modifier.testTag("filter_new_registrations")
                        )
                    }
                    UserRole.entries.forEach { role ->
                        val count = users.count { it.role == role.name }
                        FilterChip(
                            selected = !onlyNewRegistrations && selectedRoleFilter == role,
                            onClick = {
                                onlyNewRegistrations = false
                                selectedRoleFilter = if (selectedRoleFilter == role) null else role
                            },
                            label = { Text("${role.shortLabel} ($count)") }
                        )
                    }
                }
            }

            when (usersState) {
                is UiState.Loading -> item { LoadingStateBox() }
                is UiState.Error -> item { ErrorStateCard(usersState.message) }
                is UiState.Success -> {
                    if (filteredUsers.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Filled.ManageAccounts,
                                title = if (onlyNewRegistrations) {
                                    "Nenhum novo cadastro pendente"
                                } else {
                                    "Nenhum usuário encontrado neste filtro"
                                },
                                subtitle = "Novas contas Google aparecem automaticamente aqui assim que acessam o aplicativo para você promover ou vincular.",
                                actionLabel = "Adicionar Usuário",
                                onActionClick = {
                                    editingUser = null
                                    showFormDialog = true
                                }
                            )
                        }
                    } else {
                        items(filteredUsers, key = { it.email.ifBlank { it.id } }) { user ->
                            StudioUserCard(
                                user = user,
                                isNewRegistration = isNewRegistration(user),
                                onEdit = {
                                    editingUser = user
                                    showFormDialog = true
                                },
                                onPromoteRole = { targetRole ->
                                    val linkedStudent = if (targetRole == UserRole.ALUNO) {
                                        user.linkedStudentName.ifBlank { user.displayName }
                                    } else {
                                        ""
                                    }
                                    onSaveUser(
                                        user.copy(
                                            role = targetRole.name,
                                            active = true,
                                            linkedStudentName = linkedStudent
                                        )
                                    )
                                },
                                onToggleActive = { active ->
                                    onSaveUser(user.copy(active = active))
                                },
                                onDelete = {
                                    onDeleteUser(user.email.ifBlank { user.id })
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showFormDialog) {
        StudioUserFormDialog(
            initial = editingUser,
            onDismiss = { showFormDialog = false },
            onConfirm = { studioUser ->
                onSaveUser(studioUser)
                showFormDialog = false
            }
        )
    }
}

@Composable
private fun RoleCapabilityCard(role: UserRole) {
    val (icon, accent) = roleVisuals(role)
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(12.dp)
        ) {
            Surface(
                color = accent.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = role.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = role.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudioUserCard(
    user: StudioUser,
    isNewRegistration: Boolean,
    onEdit: () -> Unit,
    onPromoteRole: (UserRole) -> Unit,
    onToggleActive: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val role = UserRole.fromRaw(user.role)
    val (_, accent) = roleVisuals(role)
    val isMaster = user.email.equals(MASTER_ADMIN_EMAIL, ignoreCase = true)
    var promoteMenuOpen by remember { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("studio_user_card_${user.email}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = user.displayName.ifBlank { user.email },
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = user.email,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!isMaster) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Filled.Edit, contentDescription = "Editar usuário")
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                            Icon(
                                Icons.Filled.DeleteOutline,
                                contentDescription = "Remover usuário",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    StatusPill(
                        label = role.label,
                        containerColor = accent.copy(alpha = 0.14f),
                        contentColor = accent
                    )
                    if (isNewRegistration) {
                        StatusPill(
                            label = "Novo cadastro",
                            containerColor = AmberKinetic.copy(alpha = 0.16f),
                            contentColor = AmberKinetic
                        )
                    }
                    if (isMaster) {
                        StatusPill(
                            label = "Permanente",
                            containerColor = EmeraldPrimary.copy(alpha = 0.14f),
                            contentColor = EmeraldPrimary
                        )
                    } else if (!user.active) {
                        StatusPill(
                            label = "Bloqueado",
                            containerColor = CoralAlert.copy(alpha = 0.14f),
                            contentColor = CoralAlert
                        )
                    }
                }
                if (!isMaster) {
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = user.active,
                        onCheckedChange = onToggleActive
                    )
                }
            }

            if (!isMaster) {
                Spacer(Modifier.height(10.dp))
                Box(modifier = Modifier.fillMaxWidth()) {
                    FilledTonalButton(
                        onClick = { promoteMenuOpen = true },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("promote_user_${user.email}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Upgrade,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isNewRegistration) {
                                "Promover / Definir Tipo"
                            } else {
                                "Promover / Alterar Perfil"
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    DropdownMenu(
                        expanded = promoteMenuOpen,
                        onDismissRequest = { promoteMenuOpen = false }
                    ) {
                        UserRole.entries.forEach { option ->
                            val (optionIcon, optionAccent) = roleVisuals(option)
                            val isCurrent = option == role && !isNewRegistration
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(
                                            text = if (option == UserRole.ALUNO && isNewRegistration) {
                                                "${option.label} (Vincular ao estúdio)"
                                            } else {
                                                option.label
                                            },
                                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
                                        )
                                        Text(
                                            text = option.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = optionIcon,
                                        contentDescription = null,
                                        tint = optionAccent
                                    )
                                },
                                trailingIcon = if (isCurrent) {
                                    {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = "Perfil atual",
                                            tint = EmeraldPrimary
                                        )
                                    }
                                } else null,
                                onClick = {
                                    promoteMenuOpen = false
                                    onPromoteRole(option)
                                }
                            )
                        }
                    }
                }
            }

            if (role == UserRole.ALUNO && user.linkedStudentName.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Aluno vinculado na agenda: ${user.linkedStudentName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = CobaltAccent
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudioUserFormDialog(
    initial: StudioUser?,
    onDismiss: () -> Unit,
    onConfirm: (StudioUser) -> Unit
) {
    val isEditing = initial != null
    var email by remember { mutableStateOf(initial?.email ?: "") }
    var displayName by remember { mutableStateOf(initial?.displayName ?: "") }
    var role by remember { mutableStateOf(UserRole.fromRaw(initial?.role ?: UserRole.PROFESSOR.name)) }
    var linkedStudentName by remember { mutableStateOf(initial?.linkedStudentName ?: "") }
    var active by remember { mutableStateOf(initial?.active ?: true) }
    var roleMenuOpen by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEditing) "Editar Acesso de Usuário" else "Liberar Novo Acesso") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                if (errorText != null) {
                    Text(
                        text = errorText.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it.trim().lowercase() },
                    enabled = !isEditing,
                    label = { Text("E-mail da conta Google *") },
                    placeholder = { Text("exemplo@gmail.com") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("user_email_input")
                )
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it.take(80) },
                    label = { Text("Nome completo *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("user_name_input")
                )
                ExposedDropdownMenuBox(
                    expanded = roleMenuOpen,
                    onExpandedChange = { roleMenuOpen = it }
                ) {
                    OutlinedTextField(
                        value = role.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Tipo de usuário *") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = roleMenuOpen) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                            .testTag("user_role_selector")
                    )
                    ExposedDropdownMenu(
                        expanded = roleMenuOpen,
                        onDismissRequest = { roleMenuOpen = false }
                    ) {
                        UserRole.entries.forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(option.label, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            option.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                },
                                onClick = {
                                    role = option
                                    roleMenuOpen = false
                                }
                            )
                        }
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = role.description,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                if (role == UserRole.ALUNO) {
                    OutlinedTextField(
                        value = linkedStudentName,
                        onValueChange = { linkedStudentName = it.take(80) },
                        label = { Text("Nome do aluno (pré-preenchido na reserva)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                HorizontalDivider()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Acesso ativo", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = if (active) "Pode entrar no app com esta conta" else "Acesso bloqueado temporariamente",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = active, onCheckedChange = { active = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanEmail = email.trim().lowercase()
                    val cleanName = displayName.trim()
                    val emailValid = Regex("^[a-z0-9._%+\\-]+@[a-z0-9.\\-]+\\.[a-z]{2,}$").matches(cleanEmail)
                    when {
                        !emailValid -> errorText = "Informe um e-mail válido."
                        cleanName.isEmpty() -> errorText = "Informe o nome do usuário."
                        else -> onConfirm(
                            (initial ?: StudioUser()).copy(
                                email = cleanEmail,
                                displayName = cleanName,
                                role = role.name,
                                active = active,
                                linkedStudentName = if (role == UserRole.ALUNO) linkedStudentName.trim() else ""
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("save_studio_user_button")
            ) {
                Text("Salvar Acesso")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

private fun roleVisuals(role: UserRole): Pair<ImageVector, Color> = when (role) {
    UserRole.ADMIN_TOTAL -> Icons.Filled.AdminPanelSettings to EmeraldPrimary
    UserRole.ADMIN_SEM_FINANCEIRO -> Icons.Filled.Shield to CobaltAccent
    UserRole.PROFESSOR -> Icons.Filled.FitnessCenter to AmberKinetic
    UserRole.ALUNO -> Icons.Filled.Person to Color(0xFF7C3AED)
}
