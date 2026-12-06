package com.example.electra.ui.screen

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockReset
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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
import com.example.electra.ui.components.BarraSuperior
import com.example.electra.ui.components.BotonCarga
import com.example.electra.ui.components.CampoValidado
import com.example.electra.ui.components.MensajeError
import com.example.electra.ui.components.TituloSeccion
import com.example.electra.ui.components.sacudir
import com.example.electra.ui.theme.AzulPrincipal
import com.example.electra.ui.theme.AzulSuave
import com.example.electra.ui.theme.ElectraTheme
import com.example.electra.ui.theme.Fondo
import com.example.electra.ui.theme.Superficie
import com.example.electra.ui.theme.TextoSecundario
import com.example.electra.ui.theme.AzulOscuro
import androidx.compose.ui.text.font.FontWeight
import com.example.electra.ui.viewmodel.EditarCuentaViewModel

/**
 * Formulario del administrador para cambiar el usuario, el nombre y la contraseña de una cuenta.
 * [onGuardada] recibe true si hay que volver a iniciar sesión (el admin cambió su propio acceso).
 */
@Composable
fun EditarCuenta(
    viewModel: EditarCuentaViewModel,
    onVolverClick: () -> Unit = {},
    onGuardada: (debeIniciarSesion: Boolean) -> Unit = {}
) {
    val estado by viewModel.uiState.collectAsStateWithLifecycle()
    var contrasenaVisible by rememberSaveable { mutableStateOf(false) }
    var confirmarVisible by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(estado.guardada) {
        if (estado.guardada) {
            viewModel.guardadaConsumida()
            onGuardada(estado.debeIniciarSesion)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Fondo)
    ) {
        BarraSuperior(titulo = "Editar cuenta", subtitulo = "@${estado.original}", onVolver = onVolverClick)

        if (estado.cargando) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Column
        }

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
                    TituloSeccion("Datos de acceso")

                    CampoValidado(
                        valor = estado.nombre,
                        onCambio = viewModel::onNombreChange,
                        etiqueta = "Nombre completo",
                        icono = Icons.Outlined.Person,
                        error = estado.errorNombre,
                        valido = estado.nombreValido,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                    )

                    CampoValidado(
                        valor = estado.usuario,
                        onCambio = viewModel::onUsuarioChange,
                        etiqueta = "Usuario (para iniciar sesión)",
                        icono = Icons.Outlined.AlternateEmail,
                        error = estado.errorUsuario,
                        valido = estado.cambiaUsuario && estado.usuarioValido,
                        placeholder = "admin@demo.cl",
                        maxCaracteres = 50,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next)
                    )

                    TituloSeccion("Nueva contraseña (opcional)", modifier = Modifier.padding(top = 4.dp))
                    Text(
                        text = "Déjala vacía para mantener la contraseña actual.",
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
                        accionExtra = { BotonVisibilidad(contrasenaVisible) { contrasenaVisible = !contrasenaVisible } }
                    )

                    // Los requisitos aparecen solo cuando se empieza a escribir una contraseña nueva.
                    AnimatedVisibility(visible = estado.cambiaContrasena) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                                accionExtra = { BotonVisibilidad(confirmarVisible) { confirmarVisible = !confirmarVisible } }
                            )
                        }
                    }
                }
            }

            if (estado.esTuCuenta) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AzulSuave, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Info, contentDescription = null, tint = AzulPrincipal, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Es tu cuenta: si cambias tu usuario o tu contraseña, se cerrará la sesión para que entres con los datos nuevos.",
                        fontSize = 13.sp,
                        color = AzulPrincipal
                    )
                }
            }

            MensajeError(estado.errorGeneral)

            BotonCarga(
                texto = "Guardar cambios",
                icono = Icons.Outlined.ManageAccounts,
                cargando = estado.guardando,
                onClick = viewModel::guardar
            )

            TextButton(onClick = onVolverClick, modifier = Modifier.fillMaxWidth()) {
                Text(text = "Cancelar", color = AzulPrincipal)
            }
        }
    }

    // Confirmación antes de cambiar el usuario o la contraseña (datos con los que se inicia sesión).
    if (estado.confirmando) {
        AlertDialog(
            onDismissRequest = viewModel::cancelarConfirmacion,
            icon = { Icon(Icons.Outlined.ManageAccounts, contentDescription = null, tint = AzulPrincipal) },
            title = { Text("¿Cambiar los datos de acceso?", fontWeight = FontWeight.Bold, color = AzulOscuro) },
            text = { Text(estado.mensajeConfirmacion) },
            confirmButton = {
                TextButton(onClick = viewModel::confirmarGuardado) { Text("Continuar", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = viewModel::cancelarConfirmacion) { Text("Cancelar", color = TextoSecundario) }
            }
        )
    }
}

@Preview(showBackground = true, showSystemUi = true, name = "Claro")
@Preview(showBackground = true, showSystemUi = true, name = "Oscuro", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun EditarCuentaPreview() {
    ElectraTheme {
        EditarCuenta(
            viewModel = viewModel { EditarCuentaViewModel(UsuariosRepositoryEnMemoria(), SesionEnMemoria("admin"), "camila") }
        )
    }
}
