package com.example.electra.ui.screen

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.electra.data.EnvioPendientes
import com.example.electra.data.PendientesEnMemoria
import com.example.electra.data.PruebasRepositoryEnMemoria
import com.example.electra.data.ResultadoEnvio
import com.example.electra.data.SesionEnMemoria
import com.example.electra.model.OpcionesPrueba
import com.example.electra.model.PruebaPendiente
import com.example.electra.ui.components.BarraSuperior
import com.example.electra.ui.components.BotonCarga
import com.example.electra.ui.theme.AzulOscuro
import com.example.electra.ui.theme.AzulPrincipal
import com.example.electra.ui.theme.ElectraTheme
import com.example.electra.ui.theme.Fondo
import com.example.electra.ui.theme.NaranjaPendiente
import com.example.electra.ui.theme.NaranjaSuave
import com.example.electra.ui.theme.RojoError
import com.example.electra.ui.theme.Superficie
import com.example.electra.ui.theme.TextoSecundario
import com.example.electra.ui.theme.VerdeExito
import com.example.electra.ui.theme.VerdeSuave
import com.example.electra.ui.viewmodel.PendientesViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pruebas registradas sin conexión que siguen guardadas en el teléfono (Room). Se envían solas al
 * volver la conexión; aquí además se pueden enviar a mano o descartar.
 */
@Composable
fun PruebasPendientes(
    viewModel: PendientesViewModel,
    onVolverClick: () -> Unit = {}
) {
    val estado by viewModel.uiState.collectAsStateWithLifecycle()
    var porDescartar by rememberSaveable { mutableStateOf<Long?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Fondo)
    ) {
        BarraSuperior(
            titulo = "Pendientes de envío",
            subtitulo = "Guardadas en este teléfono",
            onVolver = onVolverClick
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "Estas pruebas se registraron sin conexión. Se envían solas cuando vuelve la señal; " +
                            "también puedes enviarlas ahora.",
                    fontSize = 13.sp,
                    color = TextoSecundario
                )
            }

            item {
                AnimatedVisibility(
                    visible = estado.resultado != null,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    estado.resultado?.let { MensajeEnvio(it, onCerrar = viewModel::mensajeVisto) }
                }
            }

            when {
                estado.cargando -> item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = AzulPrincipal)
                    }
                }
                estado.vacia -> item { SinPendientes() }
                else -> items(estado.pendientes, key = { it.id }) { pendiente ->
                    TarjetaPendiente(
                        pendiente = pendiente,
                        onDescartar = { porDescartar = pendiente.id },
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }

        AnimatedVisibility(visible = estado.pendientes.isNotEmpty()) {
            BotonCarga(
                texto = "Enviar ahora (${estado.pendientes.size})",
                icono = Icons.Outlined.CloudUpload,
                cargando = estado.enviando,
                onClick = viewModel::enviarAhora,
                modifier = Modifier.padding(20.dp)
            )
        }
    }

    porDescartar?.let { id ->
        AlertDialog(
            onDismissRequest = { porDescartar = null },
            title = { Text("¿Descartar esta prueba?") },
            text = { Text("Se borrará del teléfono y no se enviará al servidor. No se puede deshacer.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.descartar(id)
                    porDescartar = null
                }) { Text("Descartar", color = RojoError) }
            },
            dismissButton = {
                TextButton(onClick = { porDescartar = null }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun TarjetaPendiente(
    pendiente: PruebaPendiente,
    onDescartar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val prueba = pendiente.prueba
    val aprobada = prueba.resultado == OpcionesPrueba.APROBADO
    val guardada = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date(pendiente.guardadaEn))

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Superficie),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.CloudOff,
                contentDescription = "Sin enviar",
                tint = NaranjaPendiente,
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "${prueba.equipo} · ${prueba.tipoPrueba}",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AzulOscuro
                )
                Text(
                    text = "${prueba.medicion} ${prueba.unidad} · ${prueba.resultado}",
                    fontSize = 13.sp,
                    color = if (aprobada) VerdeExito else RojoError
                )
                Text(
                    text = "Medida el ${prueba.fecha} ${prueba.hora} · guardada $guardada" +
                            if (pendiente.intentos > 0) " · ${pendiente.intentos} intento(s) fallido(s)" else "",
                    fontSize = 12.sp,
                    color = TextoSecundario
                )
            }
            IconButton(onClick = onDescartar) {
                Icon(Icons.Outlined.Delete, contentDescription = "Descartar prueba", tint = RojoError)
            }
        }
    }
}

@Composable
private fun MensajeEnvio(resultado: ResultadoEnvio, onCerrar: () -> Unit) {
    val todoBien = resultado.fallidas == 0
    val texto = when {
        resultado.nada -> "No había pruebas por enviar."
        todoBien -> "Se enviaron ${resultado.enviadas} prueba(s) al servidor."
        resultado.enviadas == 0 -> "No se pudo enviar. Revisa la conexión; las pruebas siguen guardadas."
        else -> "Se enviaron ${resultado.enviadas}; ${resultado.fallidas} siguen guardadas para reintentar."
    }
    Card(
        onClick = onCerrar,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = if (todoBien) VerdeSuave else NaranjaSuave)
    ) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (todoBien) Icons.Outlined.CloudDone else Icons.Outlined.CloudOff,
                contentDescription = null,
                tint = if (todoBien) VerdeExito else NaranjaPendiente
            )
            Spacer(Modifier.width(10.dp))
            Text(texto, fontSize = 13.sp, color = AzulOscuro)
        }
    }
}

@Composable
private fun SinPendientes() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(Icons.Outlined.CloudDone, contentDescription = null, tint = VerdeExito, modifier = Modifier.size(48.dp))
        Text("Todo enviado", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = AzulOscuro)
        Text(
            "No hay pruebas guardadas en el teléfono.",
            fontSize = 13.sp,
            color = TextoSecundario,
            textAlign = TextAlign.Center
        )
    }
}

@Preview(showBackground = true, showSystemUi = true, name = "Claro")
@Preview(showBackground = true, showSystemUi = true, name = "Oscuro", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun PruebasPendientesPreview() {
    ElectraTheme {
        PruebasPendientes(
            viewModel = viewModel {
                val pendientes = PendientesEnMemoria()
                PendientesViewModel(pendientes, EnvioPendientes(pendientes, PruebasRepositoryEnMemoria()), SesionEnMemoria("tec"))
            }
        )
    }
}
