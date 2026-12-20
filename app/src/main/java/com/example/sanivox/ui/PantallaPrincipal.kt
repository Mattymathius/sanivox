package com.example.sanivox.ui

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import com.example.sanivox.AlmacenTranscripciones
import com.example.sanivox.Eliminada
import com.example.sanivox.EntradaRegistro
import com.example.sanivox.Exportador
import com.example.sanivox.MainActivity
import com.example.sanivox.ProcesadorVoz.Modo
import com.example.sanivox.R
import com.example.sanivox.Transcripcion
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private val PATRON_HORA = Regex("^\\d{1,2}:\\d{2}(:\\d{2})?$")

/** Si la búsqueda es una hora (HH:mm o HH:mm:ss) la devuelve normalizada; si no, null. */
internal fun horaBuscada(texto: String): String? {
    val t = texto.trim()
    if (!PATRON_HORA.matches(t)) return null
    val partes = t.split(":")
    val h = partes[0].toInt()
    if (h > 23 || partes.drop(1).any { it.toInt() > 59 }) return null
    return (listOf("%02d".format(h)) + partes.drop(1)).joinToString(":")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaPrincipal(controlador: MainActivity) {
    val carpeta by controlador.carpetaActual
    val carpetas by controlador.carpetas
    val predeterminada by controlador.carpetaPredeterminada
    val modo by controlador.modoVoz
    val version by controlador.versionDatos

    var busqueda by remember { mutableStateOf("") }
    var dia by remember { mutableStateOf<Long?>(null) }
    var transcripciones by remember { mutableStateOf(emptyList<Transcripcion>()) }
    val seleccion = remember { mutableStateListOf<String>() }
    val modoSeleccion = seleccion.isNotEmpty()
    val listaState = rememberLazyListState()
    val filas = remember(transcripciones) { filasPorDia(transcripciones) }

    var dialogo by remember { mutableStateOf<Dialogo?>(null) }
    var mostrarCalendario by remember { mutableStateOf(false) }

    val hora = horaBuscada(busqueda)
    val filtroTexto = if (hora == null) busqueda.takeIf { it.isNotBlank() } else null

    LaunchedEffect(carpeta, filtroTexto, dia, version) {
        val anterior = transcripciones.size
        transcripciones = controlador.leerTranscripciones(filtroTexto, dia)
        seleccion.retainAll(transcripciones.map { it.id }.toSet())
        if (transcripciones.size > anterior && hora == null && transcripciones.isNotEmpty()) {
            listaState.animateScrollToItem(filasPorDia(transcripciones).lastIndex)
        }
    }
    LaunchedEffect(carpeta) { seleccion.clear() }

    val localizada = hora?.let { h -> transcripciones.firstOrNull { it.hora.startsWith(h) } }
    LaunchedEffect(localizada?.id) {
        val i = filas.indexOfFirst { it is Fila.Elemento && it.transcripcion.id == localizada?.id }
        // Una fila antes, para que la cabecera del día no la tape.
        if (i >= 0) listaState.animateScrollToItem((i - 1).coerceAtLeast(0))
    }

    BackHandler(enabled = modoSeleccion) { seleccion.clear() }

    val elegidas = transcripciones.filter { it.id in seleccion }
    val apaisado = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    val contenido: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier.padding(horizontal = 16.dp)) {
            // En horizontal falta altura y se deja el sitio para la lista.
            if (!apaisado) Marca(Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp))
            if (modoSeleccion) {
                BarraSeleccion(
                    cantidad = seleccion.size,
                    onCerrar = { seleccion.clear() },
                    onTodas = { seleccion.clear(); seleccion.addAll(transcripciones.map { it.id }) },
                    onMover = { dialogo = Dialogo.Mover(elegidas) },
                    onExportar = { formato -> controlador.exportar(formato, elegidas) },
                    onBorrar = { dialogo = Dialogo.BorrarSeleccion(elegidas) }
                )
            } else {
                Cabecera(
                    carpeta = carpeta,
                    resumen = resumenLista(transcripciones.size, hora, localizada != null),
                    esPredeterminada = carpeta == predeterminada,
                    carpetas = carpetas,
                    predeterminada = predeterminada,
                    grabando = modo == Modo.GRABANDO,
                    hayDatos = transcripciones.isNotEmpty(),
                    onElegir = controlador::cambiarCarpeta,
                    onNueva = { dialogo = Dialogo.CrearCarpeta },
                    onRenombrar = { dialogo = Dialogo.RenombrarCarpeta },
                    onEliminar = { dialogo = Dialogo.EliminarCarpeta },
                    onPredeterminada = { controlador.establecerPredeterminada(carpeta) },
                    onSeleccionar = { seleccion.addAll(transcripciones.map { it.id }) },
                    onHistorial = { dialogo = Dialogo.Historial },
                    onPapelera = { dialogo = Dialogo.Papelera },
                    onBorrarTodas = { dialogo = Dialogo.BorrarTodas },
                    onAjustes = controlador::abrirAjustes
                )
                Buscador(busqueda, onCambio = { busqueda = it })
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    BotonSecundario(
                        texto = dia?.let { formatoDia(it) } ?: "Filtrar por día",
                        icono = Icons.Default.DateRange,
                        activo = dia != null,
                        onClick = { mostrarCalendario = true },
                        modifier = Modifier.weight(1f)
                    )
                    if (dia != null) {
                        IconButton(onClick = { dia = null }) { Icon(Icons.Default.Close, contentDescription = "Quitar filtro de día") }
                    }
                    BotonCompartir(
                        habilitado = transcripciones.isNotEmpty(),
                        onExportar = { formato -> controlador.exportar(formato, transcripciones) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            if (transcripciones.isEmpty()) {
                ListaVacia(
                    hayFiltro = filtroTexto != null || dia != null,
                    modo = modo,
                    palabraInicio = controlador.palabraInicio.value.takeIf { modo == Modo.ESCUCHANDO }
                )
            } else {
                ListaTranscripciones(
                    filas = filas,
                    estado = listaState,
                    seleccion = seleccion,
                    localizada = localizada?.id,
                    onAbrir = { dialogo = Dialogo.Detalle(it) }
                )
            }
        }
    }

    if (apaisado) {
        Scaffold(Modifier.imePadding(), snackbarHost = { SnackbarHost(controlador.avisos) }) { padding ->
            Row(Modifier.fillMaxSize().padding(padding)) {
                contenido(Modifier.weight(1f).fillMaxHeight())
                PanelVoz(
                    controlador,
                    forma = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier.width(320.dp).padding(12.dp).verticalScroll(rememberScrollState())
                )
            }
        }
    } else {
        Scaffold(
            Modifier.imePadding(),
            snackbarHost = { SnackbarHost(controlador.avisos) },
            bottomBar = {
                PanelVoz(
                    controlador,
                    forma = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    margen = Modifier.navigationBarsPadding()
                )
            }
        ) { padding -> contenido(Modifier.fillMaxSize().padding(padding)) }
    }
    if (mostrarCalendario) {
        val estado = rememberDatePickerState(initialSelectedDateMillis = dia?.let { localAUtc(it) })
        DatePickerDialog(
            onDismissRequest = { mostrarCalendario = false },
            confirmButton = {
                TextButton(onClick = {
                    dia = estado.selectedDateMillis?.let { utcALocal(it) }
                    mostrarCalendario = false
                }) { Text("Aceptar") }
            },
            dismissButton = { TextButton(onClick = { mostrarCalendario = false }) { Text("Cancelar") } }
        ) { DatePicker(state = estado) }
    }

    when (val d = dialogo) {
        null -> Unit
        Dialogo.CrearCarpeta -> DialogoNombre(
            titulo = "Nueva carpeta",
            inicial = "",
            onConfirmar = { nombre -> controlador.crearCarpeta(nombre).also { if (it == null) dialogo = null } },
            onCancelar = { dialogo = null }
        )
        Dialogo.RenombrarCarpeta -> DialogoNombre(
            titulo = "Renombrar «$carpeta»",
            inicial = carpeta,
            onConfirmar = { nombre -> controlador.renombrarCarpeta(nombre).also { if (it == null) dialogo = null } },
            onCancelar = { dialogo = null }
        )
        Dialogo.EliminarCarpeta -> DialogoConfirmar(
            titulo = "¿Eliminar la carpeta «$carpeta»?",
            texto = "Sus transcripciones irán a la papelera, donde se guardan ${AlmacenTranscripciones.DIAS_PAPELERA} días. Si restauras alguna, la carpeta se vuelve a crear.",
            accion = "Eliminar carpeta",
            onConfirmar = {
                controlador.borrarCarpetaActual()?.let { controlador.avisar(it) }
                dialogo = null
            },
            onCancelar = { dialogo = null }
        )
        is Dialogo.BorrarSeleccion -> DialogoConfirmar(
            titulo = if (d.lista.size == 1) "¿Borrar la transcripción?" else "¿Borrar ${d.lista.size} transcripciones?",
            texto = "Podrás recuperarla desde la papelera durante ${AlmacenTranscripciones.DIAS_PAPELERA} días.".let { if (d.lista.size == 1) it else it.replace("recuperarla", "recuperarlas") },
            accion = "Borrar",
            onConfirmar = {
                controlador.borrarTranscripciones(d.lista)
                seleccion.clear()
                dialogo = null
            },
            onCancelar = { dialogo = null }
        )
        is Dialogo.Mover -> DialogoMover(
            cantidad = d.lista.size,
            carpetas = carpetas.filter { it != carpeta },
            onElegir = { destino ->
                controlador.moverTranscripciones(d.lista, destino)
                seleccion.clear()
                dialogo = null
            },
            onNueva = { dialogo = Dialogo.MoverANueva(d.lista) },
            onCancelar = { dialogo = null }
        )
        is Dialogo.MoverANueva -> DialogoNombre(
            titulo = "Mover a una carpeta nueva",
            inicial = "",
            onConfirmar = { nombre ->
                controlador.crearCarpeta(nombre).also {
                    if (it == null) {
                        controlador.moverTranscripciones(d.lista, nombre.trim())
                        seleccion.clear()
                        dialogo = null
                    }
                }
            },
            onCancelar = { dialogo = null }
        )
        is Dialogo.Detalle -> DialogoDetalle(
            t = d.t,
            onEditar = { dialogo = Dialogo.Editar(d.t) },
            onMover = { dialogo = Dialogo.Mover(listOf(d.t)) },
            onBorrar = { dialogo = Dialogo.BorrarSeleccion(listOf(d.t)) },
            onCerrar = { dialogo = null }
        )
        is Dialogo.Editar -> DialogoEditar(
            t = d.t,
            onGuardar = { texto ->
                controlador.editarTranscripcion(d.t, texto)
                dialogo = null
            },
            onCancelar = { dialogo = Dialogo.Detalle(d.t) }
        )
        Dialogo.Papelera -> DialogoPapelera(
            version = version,
            cargar = controlador::leerPapelera,
            onRestaurar = { controlador.restaurar(listOf(it)) },
            onEliminar = { dialogo = Dialogo.EliminarDefinitivo(it) },
            onVaciar = { dialogo = Dialogo.VaciarPapelera },
            onCerrar = { dialogo = null }
        )
        is Dialogo.EliminarDefinitivo -> DialogoConfirmar(
            titulo = "¿Eliminar definitivamente?",
            texto = "La transcripción de ${d.e.transcripcion.fecha} no se podrá recuperar.",
            accion = "Eliminar",
            onConfirmar = {
                controlador.eliminarDefinitivamente(listOf(d.e))
                dialogo = Dialogo.Papelera
            },
            onCancelar = { dialogo = Dialogo.Papelera }
        )
        Dialogo.VaciarPapelera -> DialogoConfirmar(
            titulo = "¿Vaciar la papelera?",
            texto = "Todas las transcripciones de la papelera se eliminarán definitivamente. Esta acción no se puede deshacer.",
            accion = "Vaciar",
            onConfirmar = {
                controlador.vaciarPapelera()
                dialogo = null
            },
            onCancelar = { dialogo = Dialogo.Papelera }
        )
        Dialogo.Historial -> DialogoHistorial(
            cargar = controlador::leerRegistro,
            onCerrar = { dialogo = null }
        )
        Dialogo.BorrarTodas -> DialogoConfirmar(
            titulo = "¿Borrar todas las transcripciones?",
            texto = "Todas las transcripciones de «$carpeta», no solo las que se ven con el filtro actual, irán a la papelera, donde se guardan ${AlmacenTranscripciones.DIAS_PAPELERA} días.",
            accion = "Borrar todas",
            onConfirmar = {
                controlador.borrarTodasLasTranscripciones()
                seleccion.clear()
                dialogo = null
            },
            onCancelar = { dialogo = null }
        )
    }
}

private sealed interface Dialogo {
    data object CrearCarpeta : Dialogo
    data object RenombrarCarpeta : Dialogo
    data object EliminarCarpeta : Dialogo
    data class BorrarSeleccion(val lista: List<Transcripcion>) : Dialogo
    data object BorrarTodas : Dialogo
    data class Mover(val lista: List<Transcripcion>) : Dialogo
    data class MoverANueva(val lista: List<Transcripcion>) : Dialogo
    data object Historial : Dialogo
    data class Detalle(val t: Transcripcion) : Dialogo
    data class Editar(val t: Transcripcion) : Dialogo
    data object Papelera : Dialogo
    data class EliminarDefinitivo(val e: Eliminada) : Dialogo
    data object VaciarPapelera : Dialogo
}

// ---------------------------------------------------------------- Cabecera

@Composable
private fun Cabecera(
    carpeta: String,
    resumen: String,
    esPredeterminada: Boolean,
    carpetas: List<String>,
    predeterminada: String,
    grabando: Boolean,
    hayDatos: Boolean,
    onElegir: (String) -> Unit,
    onNueva: () -> Unit,
    onRenombrar: () -> Unit,
    onEliminar: () -> Unit,
    onPredeterminada: () -> Unit,
    onSeleccionar: () -> Unit,
    onHistorial: () -> Unit,
    onPapelera: () -> Unit,
    onBorrarTodas: () -> Unit,
    onAjustes: () -> Unit
) {
    var menuCarpetas by remember { mutableStateOf(false) }
    var menuOpciones by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            Row(
                Modifier
                    .clip(MaterialTheme.shapes.medium)
                    .clickable(enabled = !grabando, onClickLabel = "Cambiar carpeta", role = Role.Button) { menuCarpetas = true }
                    .padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconoDestacado(painterResource(R.drawable.ic_carpeta), tam = 48.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f, fill = false)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            carpeta,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (esPredeterminada) {
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                Icons.Default.Star, contentDescription = "Carpeta predeterminada",
                                Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                    }
                    Text(resumen, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            DropdownMenu(expanded = menuCarpetas, onDismissRequest = { menuCarpetas = false }) {
                carpetas.forEach { nombre ->
                    DropdownMenuItem(
                        text = { Text(nombre, style = MaterialTheme.typography.bodyLarge) },
                        leadingIcon = {
                            if (nombre == carpeta) Icon(Icons.Default.Check, contentDescription = "Abierta")
                            else Icon(painterResource(R.drawable.ic_carpeta), contentDescription = null)
                        },
                        trailingIcon = if (nombre == predeterminada) {
                            { Icon(Icons.Default.Star, contentDescription = "Predeterminada", Modifier.size(18.dp)) }
                        } else null,
                        onClick = { onElegir(nombre); menuCarpetas = false }
                    )
                }
                HorizontalDivider()
                OpcionMenu("Nueva carpeta", rememberVectorPainter(Icons.Default.Add)) { menuCarpetas = false; onNueva() }
            }
        }
        Box {
            IconButton(onClick = { menuOpciones = true }, enabled = !grabando) {
                Icon(Icons.Default.MoreVert, contentDescription = "Más opciones")
            }
            DropdownMenu(expanded = menuOpciones, onDismissRequest = { menuOpciones = false }) {
                val general = carpeta == AlmacenTranscripciones.CARPETA_GENERAL
                OpcionMenu("Renombrar carpeta", rememberVectorPainter(Icons.Default.Edit), habilitada = !general) { menuOpciones = false; onRenombrar() }
                OpcionMenu(
                    if (esPredeterminada) "Ya es la predeterminada" else "Usar como predeterminada",
                    rememberVectorPainter(Icons.Default.Star),
                    habilitada = !esPredeterminada
                ) { menuOpciones = false; onPredeterminada() }
                OpcionMenu("Eliminar carpeta", rememberVectorPainter(Icons.Default.Delete), habilitada = !general, peligrosa = true) { menuOpciones = false; onEliminar() }
                HorizontalDivider()
                OpcionMenu("Seleccionar todas", rememberVectorPainter(Icons.Default.CheckCircle), habilitada = hayDatos) { menuOpciones = false; onSeleccionar() }
                OpcionMenu("Borrar todas", rememberVectorPainter(Icons.Default.Delete), habilitada = hayDatos, peligrosa = true) { menuOpciones = false; onBorrarTodas() }
                HorizontalDivider()
                OpcionMenu("Papelera", rememberVectorPainter(Icons.Default.Delete)) { menuOpciones = false; onPapelera() }
                OpcionMenu("Historial de cambios", painterResource(R.drawable.ic_historial)) { menuOpciones = false; onHistorial() }
            }
        }
        IconButton(onClick = onAjustes, enabled = !grabando) {
            Icon(Icons.Default.Settings, contentDescription = "Ajustes")
        }
    }
}

@Composable
private fun OpcionMenu(
    texto: String,
    icono: Painter,
    habilitada: Boolean = true,
    peligrosa: Boolean = false,
    onClick: () -> Unit
) {
    val error = MaterialTheme.colorScheme.error
    DropdownMenuItem(
        text = { Text(texto, style = MaterialTheme.typography.bodyLarge) },
        leadingIcon = { Icon(icono, contentDescription = null) },
        enabled = habilitada,
        colors = if (peligrosa) MenuDefaults.itemColors(textColor = error, leadingIconColor = error) else MenuDefaults.itemColors(),
        onClick = onClick
    )
}

@Composable
private fun Buscador(texto: String, onCambio: (String) -> Unit) {
    TextField(
        value = texto,
        onValueChange = onCambio,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        shape = MaterialTheme.shapes.large,
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
            if (texto.isNotEmpty()) IconButton(onClick = { onCambio("") }) {
                Icon(Icons.Default.Clear, contentDescription = "Borrar búsqueda")
            }
        },
        placeholder = { Text("Buscar texto u hora (14:05)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent
        )
    )
}

@Composable
private fun BotonSecundario(
    texto: String,
    icono: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    activo: Boolean = false,
    habilitado: Boolean = true,
    peligroso: Boolean = false
) {
    val colores = MaterialTheme.colorScheme
    FilledTonalButton(
        onClick = onClick,
        enabled = habilitado,
        shape = MaterialTheme.shapes.medium,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
        colors = when {
            peligroso -> ButtonDefaults.filledTonalButtonColors(containerColor = colores.errorContainer, contentColor = colores.onErrorContainer)
            activo -> ButtonDefaults.filledTonalButtonColors(containerColor = colores.primary, contentColor = colores.onPrimary)
            else -> ButtonDefaults.filledTonalButtonColors()
        },
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Icon(icono, contentDescription = null, Modifier.size(20.dp))
        Spacer(Modifier.width(6.dp))
        Text(texto, maxLines = 2)
    }
}

@Composable
private fun BotonCompartir(habilitado: Boolean, onExportar: (Exportador.Formato) -> Unit, modifier: Modifier = Modifier) {
    var menu by remember { mutableStateOf(false) }
    Box(modifier) {
        BotonSecundario("Compartir", Icons.Default.Share, onClick = { menu = true }, habilitado = habilitado, modifier = Modifier.fillMaxWidth())
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            Exportador.Formato.entries.forEach { f ->
                DropdownMenuItem(
                    text = { Text("Exportar ${f.extension.uppercase()}", style = MaterialTheme.typography.bodyLarge) },
                    onClick = { menu = false; onExportar(f) }
                )
            }
        }
    }
}

@Composable
private fun BarraSeleccion(
    cantidad: Int,
    onCerrar: () -> Unit,
    onTodas: () -> Unit,
    onMover: () -> Unit,
    onExportar: (Exportador.Formato) -> Unit,
    onBorrar: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.padding(vertical = 8.dp)
    ) {
        Column(Modifier.padding(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onCerrar) { Icon(Icons.Default.Close, contentDescription = "Salir de la selección") }
                Text(
                    if (cantidad == 1) "1 seleccionada" else "$cantidad seleccionadas",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onTodas) { Text("Todas") }
            }
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BotonSecundario("Mover", Icons.AutoMirrored.Filled.ArrowForward, onMover, Modifier.weight(1f))
                BotonCompartir(habilitado = true, onExportar = onExportar, modifier = Modifier.weight(1.25f))
                BotonSecundario("Borrar", Icons.Default.Delete, onBorrar, Modifier.weight(1f), peligroso = true)
            }
        }
    }
}

// ---------------------------------------------------------------- Lista

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ListaTranscripciones(
    filas: List<Fila>,
    estado: LazyListState,
    seleccion: MutableList<String>,
    localizada: String?,
    onAbrir: (Transcripcion) -> Unit
) {
    LazyColumn(
        state = estado,
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 12.dp)
    ) {
        filas.forEach { fila ->
            when (fila) {
                is Fila.Dia -> stickyHeader(key = fila.clave, contentType = "dia") {
                    Text(
                        fila.titulo,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.background)
                            .padding(horizontal = 4.dp, vertical = 8.dp)
                            .semantics { heading() }
                    )
                }
                is Fila.Elemento -> item(key = fila.transcripcion.id, contentType = "transcripcion") {
                    val t = fila.transcripcion
                    TranscripcionCard(
                        transcripcion = t,
                        seleccionada = t.id in seleccion,
                        destacada = t.id == localizada,
                        onClick = {
                            if (seleccion.isEmpty()) onAbrir(t)
                            else if (!seleccion.remove(t.id)) seleccion.add(t.id)
                        },
                        onLongClick = { if (t.id !in seleccion) seleccion.add(t.id) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TranscripcionCard(
    transcripcion: Transcripcion,
    seleccionada: Boolean,
    destacada: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val colores = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (seleccionada) colores.primaryContainer else colores.surfaceContainerLow,
        contentColor = if (seleccionada) colores.onPrimaryContainer else colores.onSurface,
        border = when {
            destacada -> BorderStroke(3.dp, colores.tertiary)
            seleccionada -> BorderStroke(2.dp, colores.primary)
            else -> BorderStroke(1.dp, colores.outlineVariant)
        },
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .combinedClickable(onLongClickLabel = "Seleccionar", onLongClick = onLongClick, onClickLabel = "Abrir", onClick = onClick)
            .semantics(mergeDescendants = true) {
                selected = seleccionada
                contentDescription = "${transcripcion.fecha}. " + (transcripcion.traza?.let { "$it. " } ?: "") +
                    (if (transcripcion.editada) "Editada. " else "") + transcripcion.texto
            }
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (seleccionada) Icon(Icons.Default.CheckCircle, contentDescription = null, Modifier.size(20.dp))
                Text(
                    transcripcion.hora,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (seleccionada) colores.onPrimaryContainer else colores.primary,
                    modifier = Modifier.weight(1f)
                )
                transcripcion.movimientos.lastOrNull()?.let { Etiqueta("De ${it.desde}", painterResource(R.drawable.ic_carpeta)) }
                if (transcripcion.editada) Etiqueta("Editada", rememberVectorPainter(Icons.Default.Edit))
            }
            Spacer(Modifier.height(4.dp))
            Text(transcripcion.texto, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun ListaVacia(hayFiltro: Boolean, modo: Modo, palabraInicio: String?) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val (titulo, detalle) = when {
            hayFiltro -> "Sin resultados" to "Ninguna transcripción coincide con el filtro."
            modo == Modo.GRABANDO -> "Te escucho" to "La primera frase aparecerá aquí en cuanto hagas una pausa."
            palabraInicio != null -> "Carpeta vacía" to "Di «$palabraInicio» o pulsa Iniciar para grabar la primera transcripción."
            else -> "Carpeta vacía" to "Pulsa Iniciar para grabar la primera transcripción."
        }
        IconoDestacado(
            if (hayFiltro) rememberVectorPainter(Icons.Default.Search) else painterResource(R.drawable.ic_microfono),
            tam = 72.dp
        )
        Spacer(Modifier.height(16.dp))
        Text(titulo, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(4.dp))
        Text(
            detalle,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

private fun resumenLista(total: Int, hora: String?, localizada: Boolean): String = when {
    hora != null && !localizada -> "Ninguna a las $hora"
    hora != null -> "Localizada la de las $hora"
    total == 1 -> "1 transcripción"
    else -> "$total transcripciones"
}
// ---------------------------------------------------------------- Diálogos

@Composable
private fun DialogoNombre(
    titulo: String,
    inicial: String,
    onConfirmar: (String) -> String?,
    onCancelar: () -> Unit
) {
    var nombre by remember { mutableStateOf(inicial) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(titulo) },
        text = {
            OutlinedTextField(
                value = nombre,
                onValueChange = { nombre = it; error = null },
                singleLine = true,
                label = { Text("Nombre de la carpeta") },
                isError = error != null,
                supportingText = { error?.let { Text(it) } }
            )
        },
        confirmButton = { TextButton(onClick = { error = onConfirmar(nombre) }) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = onCancelar) { Text("Cancelar") } }
    )
}

@Composable
private fun DialogoMover(
    cantidad: Int,
    carpetas: List<String>,
    onElegir: (String) -> Unit,
    onNueva: () -> Unit,
    onCancelar: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(if (cantidad == 1) "Mover 1 transcripción a…" else "Mover $cantidad transcripciones a…") },
        text = {
            LazyColumn {
                items(carpetas) { nombre ->
                    TextButton(
                        onClick = { onElegir(nombre) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text(nombre, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyLarge) }
                }
                item {
                    TextButton(onClick = onNueva, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Nueva carpeta…", Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onCancelar) { Text("Cancelar") } }
    )
}

@Composable
private fun DialogoDetalle(t: Transcripcion, onEditar: () -> Unit, onMover: () -> Unit, onBorrar: () -> Unit, onCerrar: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text(t.fecha, style = MaterialTheme.typography.titleMedium) },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                t.traza?.let { item { Text(it, style = MaterialTheme.typography.labelMedium) } }
                item { Text(t.texto, style = MaterialTheme.typography.bodyLarge) }
                if (t.editada) {
                    item {
                        Text(
                            "Versiones anteriores",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    itemsIndexed(t.versiones.asReversed()) { i, v ->
                        val etiqueta = if (i == t.versiones.lastIndex) "Original (dictado)" else "Versión anterior"
                        Column(Modifier.semantics(mergeDescendants = true) {}) {
                            Text("$etiqueta · sustituida el ${v.fecha}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(v.texto, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BotonSecundario("Editar", Icons.Default.Edit, onEditar, Modifier.fillMaxWidth(), activo = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BotonSecundario("Mover", Icons.AutoMirrored.Filled.ArrowForward, onMover, Modifier.weight(1f))
                    BotonSecundario("Borrar", Icons.Default.Delete, onBorrar, Modifier.weight(1f), peligroso = true)
                }
                TextButton(onClick = onCerrar, modifier = Modifier.fillMaxWidth()) { Text("Cerrar") }
            }
        }
    )
}

@Composable
private fun DialogoEditar(t: Transcripcion, onGuardar: (String) -> Unit, onCancelar: () -> Unit) {
    var campo by remember { mutableStateOf(TextFieldValue(t.texto, TextRange(t.texto.length))) }
    val texto = campo.text
    val limpio = texto.replace(Regex("\\s+"), " ").trim()
    val foco = remember { FocusRequester() }
    LaunchedEffect(Unit) { foco.requestFocus() }
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text("Corregir transcripción") },
        text = {
            OutlinedTextField(
                value = campo,
                onValueChange = { campo = it },
                label = { Text(t.fecha) },
                isError = limpio.isEmpty(),
                supportingText = {
                    Text(if (limpio.isEmpty()) "El texto no puede estar vacío" else "El texto original se conserva en el historial.")
                },
                minLines = 3,
                modifier = Modifier.fillMaxWidth().focusRequester(foco)
            )
        },
        confirmButton = {
            TextButton(onClick = { onGuardar(texto) }, enabled = limpio.isNotEmpty() && limpio != t.texto) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onCancelar) { Text("Cancelar") } }
    )
}

@Composable
private fun DialogoPapelera(
    version: Int,
    cargar: suspend () -> List<Eliminada>,
    onRestaurar: (Eliminada) -> Unit,
    onEliminar: (Eliminada) -> Unit,
    onVaciar: () -> Unit,
    onCerrar: () -> Unit
) {
    var lista by remember { mutableStateOf<List<Eliminada>?>(null) }
    LaunchedEffect(version) { lista = cargar() }
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("Papelera") },
        text = {
            val l = lista
            when {
                l == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                l.isEmpty() -> Text("La papelera está vacía.")
                else -> Column {
                    Text(
                        "Se guarda ${AlmacenTranscripciones.DIAS_PAPELERA} días desde que se borra.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(l, key = { it.archivo.name }) { e ->
                            Column {
                                Text(
                                    "${e.transcripcion.fecha} · ${e.carpeta}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(e.transcripcion.texto, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                Text("Borrada el ${e.fechaBorrado}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row {
                                    TextButton(onClick = { onRestaurar(e) }, contentPadding = PaddingValues(end = 12.dp)) { Text("Restaurar") }
                                    TextButton(onClick = { onEliminar(e) }) { Text("Eliminar", color = MaterialTheme.colorScheme.error) }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onCerrar) { Text("Cerrar") } },
        dismissButton = {
            if (!lista.isNullOrEmpty()) TextButton(onClick = onVaciar) { Text("Vaciar papelera", color = MaterialTheme.colorScheme.error) }
        }
    )
}

@Composable
private fun DialogoHistorial(cargar: suspend () -> List<EntradaRegistro>, onCerrar: () -> Unit) {
    var entradas by remember { mutableStateOf<List<EntradaRegistro>?>(null) }
    LaunchedEffect(Unit) { entradas = cargar() }
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("Historial de cambios") },
        text = {
            val lista = entradas
            when {
                lista == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                lista.isEmpty() -> Text("Todavía no hay cambios registrados.")
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(lista) { e ->
                        Column(Modifier.semantics(mergeDescendants = true) {}) {
                            Text("${e.fecha} · ${e.accion}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Text(e.detalle, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onCerrar) { Text("Cerrar") } }
    )
}

@Composable
private fun DialogoConfirmar(
    titulo: String,
    texto: String,
    accion: String,
    onConfirmar: () -> Unit,
    onCancelar: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onCancelar,
        icon = { Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
        title = { Text(titulo) },
        text = { Text(texto) },
        confirmButton = {
            Button(
                onClick = onConfirmar,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) { Text(accion) }
        },
        dismissButton = { TextButton(onClick = onCancelar) { Text("Cancelar") } }
    )
}

// ---------------------------------------------------------------- Fechas

private fun formatoDia(millis: Long): String =
    SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(millis))

// DatePicker usa medianoche UTC y el almacén la hora local.
private fun utcALocal(utc: Long): Long {
    val u = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utc }
    return Calendar.getInstance().apply {
        clear()
        set(u.get(Calendar.YEAR), u.get(Calendar.MONTH), u.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis
}

private fun localAUtc(local: Long): Long {
    val l = Calendar.getInstance().apply { timeInMillis = local }
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(l.get(Calendar.YEAR), l.get(Calendar.MONTH), l.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis
}
