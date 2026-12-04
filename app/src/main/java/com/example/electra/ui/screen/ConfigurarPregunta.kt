package com.example.electra.ui.screen

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.QuestionAnswer
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.electra.data.SesionEnMemoria
import com.example.electra.data.UsuariosRepositoryEnMemoria
import com.example.electra.model.PreguntasSeguridad
import com.example.electra.ui.components.BarraSuperior
import com.example.electra.ui.components.BotonCarga
import com.example.electra.ui.components.CampoValidado
import com.example.electra.ui.components.SelectorCampo
import com.example.electra.ui.components.TituloSeccion
import com.example.electra.ui.components.sacudir
import com.example.electra.ui.theme.AzulPrincipal
import com.example.electra.ui.theme.ElectraTheme
import com.example.electra.ui.theme.Fondo
import com.example.electra.ui.theme.Superficie
import com.example.electra.ui.theme.TextoSecundario
import com.example.electra.ui.viewmodel.ConfigurarPreguntaViewModel
import com.example.electra.validation.Validaciones

@Composable
fun ConfigurarPregunta(
    viewModel: ConfigurarPreguntaViewModel,
    onVolverClick: () -> Unit = {},
    onPreguntaGuardada: () -> Unit = {}
) {
    val estado by viewModel.uiState.collectAsStateWithLifecycle()
    var contrasenaVisible by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(estado.guardada) {
        if (estado.guardada) {
            viewModel.guardadaConsumida()
            onPreguntaGuardada()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Fondo)
    ) {
        BarraSuperior(
            titulo = "Pregunta de seguridad",
            subtitulo = if (estado.yaConfigurada) "Cambiar la pregunta actual" else "Necesaria para recuperar tu contraseña",
            onVolver = onVolverClick
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .sacudir(estado.intentosFallidos),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Superficie),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TituloSeccion("Pregunta y respuesta")
                    Text(
                        text = "Si olvidas tu contraseña, te pediremos esta respuesta. No importan las mayúsculas ni las tildes.",
                        fontSize = 13.sp,
                        color = TextoSecundario
                    )

                    SelectorCampo(
                        valor = estado.pregunta,
                        opciones = PreguntasSeguridad.CATALOGO,
                        onSeleccion = viewModel::onPreguntaChange,
                        etiqueta = "Pregunta de seguridad",
                        icono = Icons.Outlined.Quiz,
                        error = estado.errorPregunta
                    )

                    CampoValidado(
                        valor = estado.respuesta,
                        onCambio = viewModel::onRespuestaChange,
                        etiqueta = "Respuesta",
                        icono = Icons.Outlined.QuestionAnswer,
                        error = estado.errorRespuesta,
                        valido = estado.respuestaValida,
                        maxCaracteres = Validaciones.MAX_RESPUESTA,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                    )

                    TituloSeccion("Confirma que eres tú", modifier = Modifier.padding(top = 4.dp))

                    CampoValidado(
                        valor = estado.contrasena,
                        onCambio = viewModel::onContrasenaChange,
                        etiqueta = "Contraseña actual",
                        icono = Icons.Outlined.Key,
                        error = estado.errorContrasena,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                        visualTransformation = if (contrasenaVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        accionExtra = {
                            BotonVisibilidad(contrasenaVisible) { contrasenaVisible = !contrasenaVisible }
                        }
                    )
                }
            }

            BotonCarga(
                texto = "Guardar pregunta",
                icono = Icons.Outlined.Save,
                cargando = estado.guardando,
                onClick = viewModel::guardar
            )

            TextButton(onClick = onVolverClick, modifier = Modifier.fillMaxWidth()) {
                Text(text = "Cancelar", color = AzulPrincipal)
            }
        }
    }
}

@Preview(showBackground = true, showSystemUi = true, name = "Claro")
@Preview(showBackground = true, showSystemUi = true, name = "Oscuro", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun ConfigurarPreguntaPreview() {
    ElectraTheme {
        ConfigurarPregunta(
            viewModel = viewModel { ConfigurarPreguntaViewModel(UsuariosRepositoryEnMemoria(), SesionEnMemoria()) }
        )
    }
}
