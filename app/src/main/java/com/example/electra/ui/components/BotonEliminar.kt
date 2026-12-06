package com.example.electra.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.electra.ui.theme.RojoError

/**
 * Botón rojo para eliminar algo del servidor. Antes de borrar pide confirmación (no se puede
 * deshacer); mientras el servidor responde muestra un indicador, y si no se pudo, el motivo ([error]).
 */
@Composable
fun BotonEliminar(
    texto: String,
    pregunta: String,
    detalle: String,
    eliminando: Boolean,
    error: String?,
    onConfirmar: () -> Unit,
    modifier: Modifier = Modifier
) {
    var confirmando by rememberSaveable { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AnimatedVisibility(visible = error != null, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = RojoError, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(text = error.orEmpty(), color = RojoError, fontSize = 13.sp)
            }
        }

        OutlinedButton(
            onClick = { confirmando = true },
            enabled = !eliminando,
            modifier = Modifier.fillMaxWidth().height(50.dp),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.5.dp, RojoError),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = RojoError)
        ) {
            AnimatedContent(
                targetState = eliminando,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "eliminando"
            ) { cargando ->
                if (cargando) {
                    CircularProgressIndicator(color = RojoError, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Delete, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(texto, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    if (confirmando) {
        AlertDialog(
            onDismissRequest = { confirmando = false },
            icon = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = RojoError) },
            title = { Text(pregunta) },
            text = { Text(detalle) },
            confirmButton = {
                TextButton(onClick = {
                    confirmando = false
                    onConfirmar()
                }) { Text("Eliminar", color = RojoError, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmando = false }) { Text("Cancelar") }
            }
        )
    }
}
