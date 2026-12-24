package com.phonecam.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.foundation.LocalIndication
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.mutableIntStateOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.phonecam.app.CameraLink
import com.phonecam.app.Found
import com.phonecam.app.Net
import com.phonecam.app.SavedCamera
import com.phonecam.app.SavedCameras
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import com.phonecam.app.ViewerActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class Search { SEARCHING, FOUND, EMPTY, NO_WIFI }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClientScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val keyboardOpen = WindowInsets.isImeVisible
    LaunchedEffect(keyboardOpen) { if (!keyboardOpen) focus.clearFocus() }
    val scope = rememberCoroutineScope()
    var found by remember { mutableStateOf<List<Found>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var offline by remember { mutableStateOf(false) }
    var address by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    // Câmera salva que trocou de código: o endereço que ela tinha e o que foi para o formulário.
    var changedFrom by rememberSaveable { mutableStateOf("") }
    var changedTo by rememberSaveable { mutableStateOf("") }
    var saved by remember { mutableStateOf(SavedCameras.load(context)) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var opening by remember { mutableStateOf<String?>(null) }
    // O vídeo foi pedido: a tela só se arruma depois que ele a cobrir, senão pisca "No ar" antes.
    var launched by remember { mutableStateOf(false) }
    // Muda a cada volta do vídeo, para a lista reaparecer pronta, sem animar a arrumação.
    var visit by rememberSaveable { mutableIntStateOf(0) }
    var problem by rememberSaveable { mutableStateOf("") }
    // Para cada endereço salvo, onde a câmera respondeu agora ("" se não respondeu).
    val where = remember { mutableStateMapOf<String, String>() }
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    fun keep(list: List<SavedCamera>) {
        saved = list
        SavedCameras.save(context, list)
    }

    fun search() {
        if (searching) return
        searching = true
        scope.launch {
            offline = withContext(Dispatchers.IO) { Net.localAddresses().isEmpty() }
            found = withContext(Dispatchers.IO) { Net.discover() }
            found.singleOrNull()?.let { if (address.isBlank()) address = "${it.host}:${it.port}" }
            searching = false
        }
    }
    LaunchedEffect(Unit) { search() }

    // Enquanto a tela está aberta, confere a cada 5 s quais câmeras salvas estão no ar.
    LaunchedEffect(saved, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val now = withContext(Dispatchers.IO) {
                    val nearby = lazy { Net.discover() }
                    coroutineScope {
                        saved.map { camera ->
                            async { camera.address to SavedCameras.locate(camera, saved, { nearby.value }).orEmpty() }
                        }.awaitAll()
                    }
                }
                now.forEach { (saved, current) -> where[saved] = current }
                delay(5_000)
            }
        }
    }

    // O vídeo grava o giro na câmera salva: relê na volta para não sobrescrever com a lista antiga.
    LifecycleEventEffect(Lifecycle.Event.ON_START) { saved = SavedCameras.load(context) }

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (!launched) return@LifecycleEventEffect
        launched = false
        saved = SavedCameras.load(context)
        opening = null
        adding = false
        code = ""
        name = ""
        changedTo = ""
        visit++
    }

    /** Confere o código antes de abrir, e só então guarda a câmera. */
    fun open(target: String, secret: String, previous: String, known: SavedCamera?, title: String = "") {
        if (opening != null) return
        focus.clearFocus()
        opening = previous
        problem = ""
        scope.launch {
            val result = withContext(Dispatchers.IO) { CameraLink.check(target, secret) }
            // Saiu do app enquanto conferia: não abre nada por cima.
            val visible = lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
            if (result != CameraLink.Check.OK || !visible) opening = null
            when (result) {
                CameraLink.Check.OK -> {
                    val device = found.firstOrNull { "${it.host}:${it.port}" == target }?.name ?: known?.device.orEmpty()
                    val list = SavedCameras.remember(saved, SavedCamera(title, target, secret, device), previous)
                    SavedCameras.save(context, list)
                    where[target] = target
                    if (!visible) {
                        saved = list
                        return@launch
                    }
                    launched = true
                    context.startActivity(
                        Intent(context, ViewerActivity::class.java)
                            .putExtra(ViewerActivity.EXTRA_URL, "http://$target/#$secret"),
                    )
                }
                CameraLink.Check.WRONG -> {
                    // Câmera salva com código antigo: abre o formulário já no endereço dela.
                    if (known != null) {
                        adding = true
                        address = target
                        name = known.name
                        changedFrom = known.address
                        changedTo = target
                        problem = "${known.name} trocou de código. Digite o novo."
                    } else {
                        problem = "Código errado."
                    }
                    code = ""
                }
                CameraLink.Check.BLOCKED -> problem = "Muitas tentativas. Espere 1 minuto."
                CameraLink.Check.UNREACHABLE -> problem = "Não achei essa câmera. Confira se ela está ligada."
            }
        }
    }

    val ready = address.isNotBlank() && code.length == 6 && opening == null
    fun connect() {
        if (!ready) return
        val target = CameraLink.normalize(address)
        open(target, code, if (target == changedTo) changedFrom else target, null, name)
    }
    val form = saved.isEmpty() || adding

    Screen {
        TopBar("Assistir", onBack, Modifier.entrance(0))
        Text(
            if (saved.isEmpty()) "Escolha a câmera e digite o código." else "Toque numa câmera para assistir.",
            style = MaterialTheme.typography.bodyLarge,
            color = Brand.Slate,
            modifier = Modifier.entrance(1),
        )

        if (saved.isNotEmpty()) {
            AppCard(Modifier.entrance(2)) {
                Text("Minhas câmeras", style = MaterialTheme.typography.titleMedium, color = Brand.Ink)
                saved.forEach { camera -> key(camera.address, visit) {
                    val current = where[camera.address]
                    SavedRow(
                        camera,
                        online = current?.isNotEmpty(),
                        opening = opening == camera.address,
                        editing = editing == camera.address,
                        onOpen = {
                            open(current?.ifEmpty { null } ?: camera.address, camera.code, camera.address, camera)
                        },
                        onEdit = { editing = if (editing == camera.address) null else camera.address },
                        onRename = {
                            keep(SavedCameras.rename(saved, camera.address, it))
                            editing = null
                            focus.clearFocus()
                        },
                        onRemove = {
                            keep(SavedCameras.remove(saved, camera.address))
                            editing = null
                        },
                    )
                } }
                Problem(problem, visible = !form && problem.isNotEmpty())
            }
            AppButton(
                if (adding) "Fechar" else "Adicionar câmera",
                onClick = {
                    adding = !adding
                    problem = ""
                    name = ""
                    changedTo = ""
                },
                modifier = Modifier.entrance(3),
                kind = ButtonKind.TONAL,
                icon = if (adding) null else AppIcons.Plus,
            )
        }

        if (!form) return@Screen

        val status = when {
            searching -> Search.SEARCHING
            found.isNotEmpty() -> Search.FOUND
            offline -> Search.NO_WIFI
            else -> Search.EMPTY
        }
        AppCard(Modifier.entrance(2)) {
            Text("Câmeras na rede", style = MaterialTheme.typography.titleMedium, color = Brand.Ink)
            AnimatedContent(
                targetState = status,
                transitionSpec = {
                    (fadeIn(tween(Motion.MEDIUM, delayMillis = Motion.FAST)) + scaleIn(tween(Motion.MEDIUM, Motion.FAST), 0.96f)) togetherWith
                        fadeOut(tween(Motion.FAST)) using SizeTransform(clip = false)
                },
                label = "search",
            ) { current ->
                Column(
                    Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    when (current) {
                        Search.SEARCHING -> Searching()
                        Search.FOUND -> {
                            found.forEach {
                                val target = "${it.host}:${it.port}"
                                Device(it.name, target, selected = address == target) { address = target }
                            }
                            AppButton(
                                "Procurar de novo",
                                onClick = { search() },
                                kind = ButtonKind.TONAL,
                                icon = AppIcons.Refresh,
                            )
                        }
                        Search.EMPTY -> {
                            Empty(AppIcons.Search, "Nenhuma câmera por aqui", "Confira se ela está ligada ou digite o endereço abaixo.")
                            AppButton(
                                "Procurar de novo",
                                onClick = { search() },
                                kind = ButtonKind.TONAL,
                                icon = AppIcons.Refresh,
                            )
                        }
                        Search.NO_WIFI -> {
                            Empty(AppIcons.WifiOff, "Sem Wi-Fi", "Conecte-se à mesma rede do celular-câmera.")
                            AppButton(
                                "Abrir Wi-Fi",
                                onClick = { context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) },
                                icon = AppIcons.Wifi,
                            )
                            AppButton(
                                "Procurar de novo",
                                onClick = { search() },
                                kind = ButtonKind.TONAL,
                                icon = AppIcons.Refresh,
                            )
                        }
                    }
                }
            }
        }

        AppCard(Modifier.entrance(3)) {
            Text("Nome", style = MaterialTheme.typography.titleMedium, color = Brand.Ink)
            TextBox(
                name,
                { name = it.take(SavedCameras.NAME_MAX) },
                AppIcons.Edit,
                "Ex.: Portão",
                description = "Nome da câmera",
                action = ImeAction.Next,
                capitalization = KeyboardCapitalization.Sentences,
                onDone = { focus.moveFocus(FocusDirection.Down) },
            )
            Spacer(Modifier.height(4.dp))
            Text("Endereço", style = MaterialTheme.typography.titleMedium, color = Brand.Ink)
            TextBox(
                address,
                { address = it.trim() },
                AppIcons.Globe,
                "192.168.0.10:5159",
                description = "Endereço da câmera",
                keyboard = KeyboardType.Uri,
                action = ImeAction.Next,
                onDone = { focus.moveFocus(FocusDirection.Down) },
            )
            Spacer(Modifier.height(4.dp))
            Text("Código de acesso", style = MaterialTheme.typography.titleMedium, color = Brand.Ink)
            CodeInput(code, onValueChange = { code = it; problem = "" }, onDone = { connect() })
            Problem(problem)
        }

        AppButton(
            if (opening != null) "Conectando…" else "Conectar",
            onClick = { connect() },
            Modifier.entrance(4),
            enabled = ready,
            icon = AppIcons.Eye,
        )
    }
}

@Composable
private fun Problem(message: String, visible: Boolean = message.isNotEmpty()) {
    // Guarda o último texto, para ele não sumir antes de o espaço fechar.
    var shown by remember { mutableStateOf(message) }
    if (message.isNotEmpty()) shown = message
    Appear(visible, gap = 0.dp) {
        Text(
            shown,
            style = MaterialTheme.typography.labelMedium,
            color = Brand.DangerText,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun Searching() {
    Radar(size = 148.dp, coreSize = 60.dp) {
        LensLogo(Modifier.size(60.dp), animate = false)
    }
    Text("Procurando câmeras…", style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
}

@Composable
private fun Empty(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, message: String) {
    IconBadge(icon, size = 64.dp)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = Brand.Ink, textAlign = TextAlign.Center)
        Text(message, style = MaterialTheme.typography.bodyMedium, color = Brand.Slate, textAlign = TextAlign.Center)
    }
}

/** Uma câmera encontrada. */
@Composable
private fun Device(name: String, target: String, selected: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(16.dp)
    val background by animateColorAsState(if (selected) Brand.Blue50 else Brand.White, tween(Motion.MEDIUM), label = "device")
    val border by animateColorAsState(if (selected) Brand.Blue600 else Brand.Blue100, tween(Motion.MEDIUM), label = "deviceBorder")
    Row(
        Modifier
            .fillMaxWidth()
            .pressScale(source)
            .clip(shape)
            .background(background)
            .border(1.5.dp, border, shape)
            .selectable(selected, source, LocalIndication.current, role = Role.RadioButton, onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(AppIcons.Video, size = 44.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleMedium, color = Brand.Ink)
            Text(target, style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"), color = Brand.Slate)
        }
        val ring = if (selected) Color.Transparent else Brand.Blue100
        Box(Modifier.size(28.dp).border(1.5.dp, ring, CircleShape), contentAlignment = Alignment.Center) {
            androidx.compose.animation.AnimatedVisibility(
                visible = selected,
                enter = scaleIn(spring(dampingRatio = 0.5f)) + fadeIn(),
                exit = scaleOut() + fadeOut(),
            ) {
                Box(Modifier.size(28.dp).background(Brand.Blue600, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(AppIcons.Check, contentDescription = null, tint = Brand.White, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

/** Campo de uma linha com ícone; a borda só aparece e some suavemente. */
@Composable
internal fun TextBox(
    value: String,
    onValueChange: (String) -> Unit,
    icon: ImageVector,
    placeholder: String,
    description: String = placeholder,
    keyboard: KeyboardType = KeyboardType.Text,
    action: ImeAction = ImeAction.Done,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.None,
    onDone: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(16.dp)
    val glow by animateFloatAsState(if (focused) 1f else 0f, tween(300), label = "field")
    val style = MaterialTheme.typography.titleMedium.copy(color = Brand.Ink, fontFeatureSettings = "tnum")
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = style,
        cursorBrush = SolidColor(Brand.Blue600),
        interactionSource = source,
        keyboardOptions = KeyboardOptions(capitalization = capitalization, keyboardType = keyboard, imeAction = action),
        keyboardActions = KeyboardActions(onNext = { onDone() }, onDone = { onDone() }),
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = description },
        decorationBox = { field ->
            Row(
                Modifier
                    .clip(shape)
                    .background(Brand.White)
                    .border(1.5.dp + 0.5.dp * glow, lerp(Brand.Blue100, Brand.Blue600, glow), shape)
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(icon, contentDescription = null, tint = Brand.Blue600, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(12.dp))
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) {
                        Text(placeholder, style = style, color = Brand.Slate.copy(alpha = 0.75f))
                    }
                    field()
                }
            }
        },
    )
}
