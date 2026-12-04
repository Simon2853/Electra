package com.example.electra.ui.screen

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockReset
import androidx.compose.material.icons.outlined.QuestionAnswer
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.electra.data.UsuariosRepositoryEnMemoria
import com.example.electra.ui.components.BarraSuperior
import com.example.electra.ui.components.BotonCarga
import com.example.electra.ui.components.CampoValidado
import com.example.electra.ui.components.TituloSeccion
import com.example.electra.ui.components.sacudir
import com.example.electra.ui.theme.AzulOscuro
import com.example.electra.ui.theme.AzulPrincipal
import com.example.electra.ui.theme.AzulSuave
import com.example.electra.ui.theme.ElectraTheme
import com.example.electra.ui.theme.Fondo
import com.example.electra.ui.theme.NaranjaPendiente
import com.example.electra.ui.theme.NaranjaSuave
import com.example.electra.ui.theme.RojoError
import com.example.electra.ui.theme.RojoSuave
import com.example.electra.ui.theme.Superficie
import com.example.electra.ui.theme.TextoSecundario
import com.example.electra.ui.viewmodel.EtapaRecuperacion
import com.example.electra.ui.viewmodel.RecuperarContrasenaUiState
import com.example.electra.ui.viewmodel.RecuperarContrasenaViewModel

@Composable
fun RecuperarContrasena(
    viewModel: RecuperarContrasenaViewModel,
    onVolverClick: () -> Unit = {},
    onContrasenaRestablecida: () -> Unit = {}
) {
    val estado by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(estado.restablecida) {
        if (estado.restablecida) {
            viewModel.restablecidaConsumida()
            onContrasenaRestablecida()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Fondo)
    ) {
        BarraSuperior(titulo = "Recuperar contraseña", subtitulo = "Restablece tu acceso", onVolver = onVolverClick)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            IndicadorPasos(estado.etapa)

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .sacudir(estado.intentosFallidos),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Superficie),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                // Cada etapa entra desde la derecha al avanzar y desde la izquierda al retroceder.
                AnimatedContent(
                    targetState = estado.etapa,
                    transitionSpec = {
                        val avanza = targetState.ordinal > initialState.ordinal
                        (slideInHorizontally { ancho -> if (avanza) ancho else -ancho } + fadeIn()) togetherWith
                                (slideOutHorizontally { ancho -> if (avanza) -ancho else ancho } + fadeOut())
                    },
                    label = "etapaRecuperacion"
                ) { etapa ->
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        when (etapa) {
                            EtapaRecuperacion.USUARIO -> EtapaUsuario(estado, viewModel)
                            EtapaRecuperacion.PREGUNTA -> EtapaPregunta(estado, viewModel)
                            EtapaRecuperacion.NUEVA_CONTRASENA -> EtapaNuevaContrasena(estado, viewModel)
                        }

                        Aviso(estado.aviso, Icons.Outlined.ErrorOutline, RojoError, RojoSuave)
                        Aviso(estado.textoBloqueo, Icons.Outlined.HourglassTop, NaranjaPendiente, NaranjaSuave)
                    }
                }
            }

            BotonCarga(
                texto = when (estado.etapa) {
                    EtapaRecuperacion.USUARIO -> "Continuar"
                    EtapaRecuperacion.PREGUNTA -> "Verificar respuesta"
                    EtapaRecuperacion.NUEVA_CONTRASENA -> "Restablecer contraseña"
                },
                icono = when (estado.etapa) {
                    EtapaRecuperacion.USUARIO -> Icons.AutoMirrored.Outlined.ArrowForward
                    EtapaRecuperacion.PREGUNTA -> Icons.Outlined.VerifiedUser
                    EtapaRecuperacion.NUEVA_CONTRASENA -> Icons.Outlined.LockReset
                },
                cargando = estado.cargando,
                habilitado = !estado.bloqueado,
                onClick = viewModel::continuar
            )

            TextButton(onClick = onVolverClick, modifier = Modifier.fillMaxWidth()) {
                Text(text = "Volver al inicio de sesión", color = AzulPrincipal)
            }
        }
    }
}

/** "Paso 1 de 2" con una barra que avanza animada. */
@Composable
private fun IndicadorPasos(etapa: EtapaRecuperacion) {
    val progreso by animateFloatAsState(
        targetValue = etapa.paso / EtapaRecuperacion.TOTAL_PASOS.toFloat(),
        label = "progresoRecuperacion"
    )
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = if (etapa.paso == 1) "Verifica tu identidad" else "Crea tu nueva contraseña",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = AzulOscuro
            )
            Text(text = "Paso ${etapa.paso} de ${EtapaRecuperacion.TOTAL_PASOS}", fontSize = 13.sp, color = TextoSecundario)
        }
        LinearProgressIndicator(
            progress = { progreso },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp),
            color = AzulPrincipal,
            trackColor = Superficie
        )
    }
}

@Composable
private fun EtapaUsuario(estado: RecuperarContrasenaUiState, viewModel: RecuperarContrasenaViewModel) {
    TituloSeccion("¿Cuál es tu usuario?")
    Text(
        text = "Te mostraremos la pregunta de seguridad que elegiste al crear tu cuenta.",
        fontSize = 13.sp,
        color = TextoSecundario
    )
    CampoValidado(
        valor = estado.usuario,
        onCambio = viewModel::onUsuarioChange,
        etiqueta = "Nombre de usuario",
        icono = Icons.Outlined.AccountCircle,
        error = estado.errorUsuario,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done)
    )
}

@Composable
private fun EtapaPregunta(estado: RecuperarContrasenaUiState, viewModel: RecuperarContrasenaViewModel) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.AccountCircle, contentDescription = null, tint = AzulPrincipal)
        Spacer(Modifier.width(8.dp))
        Text(text = estado.usuario.trim(), fontWeight = FontWeight.Bold, color = AzulOscuro, modifier = Modifier.weight(1f))
        TextButton(onClick = viewModel::cambiarUsuario, enabled = !estado.cargando) {
            Text("Cambiar", color = AzulPrincipal)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(AzulSuave, RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.Quiz, contentDescription = null, tint = AzulPrincipal)
        Spacer(Modifier.width(10.dp))
        Text(text = estado.pregunta, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = AzulOscuro)
    }

    CampoValidado(
        valor = estado.respuesta,
        onCambio = viewModel::onRespuestaChange,
        etiqueta = "Tu respuesta",
        icono = Icons.Outlined.QuestionAnswer,
        error = estado.errorRespuesta,
        readOnly = estado.bloqueado,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done)
    )
    Text(
        text = "No importan las mayúsculas ni las tildes.",
        fontSize = 12.sp,
        color = TextoSecundario
    )
}

@Composable
private fun EtapaNuevaContrasena(estado: RecuperarContrasenaUiState, viewModel: RecuperarContrasenaViewModel) {
    var contrasenaVisible by rememberSaveable { mutableStateOf(false) }
    var confirmarVisible by rememberSaveable { mutableStateOf(false) }

    TituloSeccion("Nueva contraseña")
    Text(
        text = "Identidad verificada. Elige una contraseña distinta de la anterior.",
        fontSize = 13.sp,
        color = TextoSecundario
    )

    CampoValidado(
        valor = estado.contrasena,
        onCambio = viewModel::onContrasenaChange,
        etiqueta = "Nueva contraseña",
        icono = Icons.Outlined.Lock,
        error = estado.errorContrasena,
        valido = estado.contrasenaValida,
        maxCaracteres = 20,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
        visualTransformation = if (contrasenaVisible) VisualTransformation.None else PasswordVisualTransformation(),
        accionExtra = {
            BotonVisibilidad(contrasenaVisible) { contrasenaVisible = !contrasenaVisible }
        }
    )

    IndicadorFortaleza(estado.requisitos)

    CampoValidado(
        valor = estado.confirmar,
        onCambio = viewModel::onConfirmarChange,
        etiqueta = "Confirmar contraseña",
        icono = Icons.Outlined.LockReset,
        error = estado.errorConfirmar,
        valido = estado.confirmarValido,
        maxCaracteres = 20,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
        visualTransformation = if (confirmarVisible) VisualTransformation.None else PasswordVisualTransformation(),
        accionExtra = {
            BotonVisibilidad(confirmarVisible) { confirmarVisible = !confirmarVisible }
        }
    )
}

/** Mensaje con ícono que aparece y desaparece animado; [texto] null lo oculta. */
@Composable
private fun Aviso(texto: String?, icono: ImageVector, color: Color, fondo: Color) {
    // Mantiene el último texto mientras se anima la salida.
    var ultimo by rememberSaveable { mutableStateOf("") }
    if (texto != null) ultimo = texto

    AnimatedVisibility(visible = texto != null) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(fondo, RoundedCornerShape(10.dp))
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icono, contentDescription = null, tint = color)
            Spacer(Modifier.width(8.dp))
            Text(text = ultimo, color = color, fontSize = 13.sp)
        }
    }
}

@Preview(showBackground = true, showSystemUi = true, name = "Claro")
@Preview(showBackground = true, showSystemUi = true, name = "Oscuro", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun RecuperarContrasenaPreview() {
    ElectraTheme {
        RecuperarContrasena(viewModel = viewModel { RecuperarContrasenaViewModel(UsuariosRepositoryEnMemoria()) })
    }
}
