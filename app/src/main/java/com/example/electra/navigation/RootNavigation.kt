package com.example.electra.navigation

import android.widget.Toast
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.platform.LocalContext
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.navigation.compose.currentBackStackEntryAsState
import com.example.electra.data.rolActual
import com.example.electra.model.Rol
import com.example.electra.ui.components.AccesoRestringido
import com.example.electra.ui.screen.Usuarios
import com.example.electra.ui.screen.EditarCuenta
import com.example.electra.ui.viewmodel.EditarCuentaViewModel
import com.example.electra.ui.viewmodel.UsuariosViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.electra.data.AppContainer
import com.example.electra.ui.screen.CambiarContrasena
import com.example.electra.ui.screen.ConfigurarPregunta
import com.example.electra.ui.screen.ConfirmacionPrueba
import com.example.electra.ui.screen.CrearProtocolo
import com.example.electra.ui.screen.DetalleEquipo
import com.example.electra.ui.screen.DetalleProtocolo
import com.example.electra.ui.screen.DetallePrueba
import com.example.electra.ui.screen.EditarPerfil
import com.example.electra.ui.screen.Equipos
import com.example.electra.ui.screen.HistorialEquipo
import com.example.electra.ui.screen.Home
import com.example.electra.ui.screen.Login
import com.example.electra.ui.screen.Perfil
import com.example.electra.ui.screen.Protocolos
import com.example.electra.ui.screen.PruebasPendientes
import com.example.electra.ui.screen.RecuperarContrasena
import com.example.electra.ui.screen.RegistrarPrueba
import com.example.electra.ui.screen.Registro
import com.example.electra.ui.viewmodel.CambiarContrasenaViewModel
import com.example.electra.ui.viewmodel.ConfigurarPreguntaViewModel
import com.example.electra.ui.viewmodel.CrearProtocoloViewModel
import com.example.electra.ui.viewmodel.DetalleProtocoloViewModel
import com.example.electra.ui.viewmodel.DetallePruebaViewModel
import com.example.electra.ui.viewmodel.EditarPerfilViewModel
import com.example.electra.ui.viewmodel.HistorialEquipoViewModel
import com.example.electra.ui.viewmodel.HomeViewModel
import com.example.electra.ui.viewmodel.LoginViewModel
import com.example.electra.ui.viewmodel.PendientesViewModel
import com.example.electra.ui.viewmodel.PerfilViewModel
import com.example.electra.ui.viewmodel.ProtocolosViewModel
import com.example.electra.ui.viewmodel.RecuperarContrasenaViewModel
import com.example.electra.ui.viewmodel.RegistrarPruebaViewModel
import com.example.electra.ui.viewmodel.RegistroViewModel

private const val DURACION_TRANSICION = 350

@Composable
fun RootNavigation(contenedor: AppContainer) {
    val navController = rememberNavController()

    val inicio = remember { if (contenedor.sesion.usuarioActual() != null) Routes.HOME else Routes.LOGIN }

    // Rol de la sesión. Se vuelve a leer en cada cambio de pantalla (cubre login, logout y cambios de rol).
    // Mientras es null no se muestran acciones ni pantallas restringidas.
    val entradaActual by navController.currentBackStackEntryAsState()
    val rol by produceState<Rol?>(initialValue = null, entradaActual?.id) {
        value = contenedor.usuarios.rolActual(contenedor.sesion)
    }

    /** Muestra [contenido] solo si el rol lo permite; si no, la pantalla de acceso restringido. */
    @Composable
    fun ConPermiso(permitido: (Rol) -> Boolean, accion: String, contenido: @Composable () -> Unit) {
        val actual = rol
        when {
            actual == null -> Unit
            permitido(actual) -> contenido()
            else -> AccesoRestringido(rol = actual, accion = accion, onVolver = { navController.popBackStack() })
        }
    }

    NavHost(
        navController = navController,
        startDestination = inicio,
        enterTransition = {
            slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(DURACION_TRANSICION)) +
                    fadeIn(tween(DURACION_TRANSICION))
        },
        exitTransition = {
            slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(DURACION_TRANSICION)) { it / 4 } +
                    fadeOut(tween(DURACION_TRANSICION))
        },
        popEnterTransition = {
            slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(DURACION_TRANSICION)) { it / 4 } +
                    fadeIn(tween(DURACION_TRANSICION))
        },
        popExitTransition = {
            slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(DURACION_TRANSICION)) +
                    fadeOut(tween(DURACION_TRANSICION))
        }
    ) {
        composable(Routes.LOGIN) {
            Login(
                viewModel = viewModel { LoginViewModel(contenedor.usuarios, contenedor.sesion) },
                onLoginClick = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.LOGIN) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onRegistroClick = { navController.navigate(Routes.REGISTRO) },
                onRecuperarClick = { navController.navigate(Routes.RECUPERAR_CONTRASENA) },
                sinConexion = contenedor.conexion.sinConexion.collectAsStateWithLifecycle().value
            )
        }

        composable(Routes.RECUPERAR_CONTRASENA) {
            RecuperarContrasena(
                viewModel = viewModel { RecuperarContrasenaViewModel(contenedor.usuarios) },
                onVolverClick = { navController.popBackStack() },
                onContrasenaRestablecida = { navController.popBackStack() }
            )
        }

        composable(Routes.REGISTRO) {
            Registro(
                viewModel = viewModel { RegistroViewModel(contenedor.usuarios) },
                onVolverClick = { navController.popBackStack() },
                onRegistroExitoso = { navController.popBackStack() }
            )
        }

        composable(Routes.HOME) {
            Home(
                viewModel = viewModel {
                    HomeViewModel(contenedor.pruebas, contenedor.protocolos, contenedor.usuarios, contenedor.sesion, contenedor.pendientes)
                },
                onNavigate = { route -> navController.navigate(route) }
            )
        }

        composable(Routes.EQUIPOS) {
            Equipos(
                onEquipoClick = { codigo -> navController.navigate(Routes.detalleEquipo(codigo)) },
                onVolverClick = { navController.popBackStack() }
            )
        }

        composable(
            route = Routes.DETALLE_EQUIPO_PARAM,
            arguments = listOf(navArgument("codigo") { type = NavType.StringType })
        ) { backStackEntry ->
            val codigoEquipo = backStackEntry.arguments?.getString("codigo").orEmpty()

            DetalleEquipo(
                codigoEquipo = codigoEquipo,
                onVolverClick = { navController.popBackStack() },
                onNuevaPruebaClick = { navController.navigate(Routes.registrarPrueba(codigoEquipo)) },
                puedeRegistrarPruebas = rol?.puedeRegistrarPruebas == true,
                onHistorialClick = { navController.navigate(Routes.historialEquipo(codigoEquipo)) },
                onProtocolosClick = { navController.navigate(Routes.PROTOCOLOS) }
            )
        }

        composable(
            route = Routes.REGISTRAR_PRUEBA_PARAM,
            arguments = listOf(navArgument("codigo") { type = NavType.StringType })
        ) { backStackEntry ->
            val codigoEquipo = backStackEntry.arguments?.getString("codigo").orEmpty()

            ConPermiso({ it.puedeRegistrarPruebas }, "registrar pruebas") {
                RegistrarPrueba(
                    viewModel = viewModel {
                        RegistrarPruebaViewModel(
                            contenedor.pruebas, contenedor.ubicacion, codigoEquipo, climaRepositorio = contenedor.clima,
                            pendientes = contenedor.pendientes,
                            sinConexion = { contenedor.conexion.sinConexion.value },
                            usuarioActual = contenedor.sesion::usuarioActual
                        )
                    },
                    onVolverClick = { navController.popBackStack() },
                    onPruebaGuardada = { id ->

                        navController.navigate(Routes.confirmacionPrueba(id)) {
                            popUpTo(Routes.REGISTRAR_PRUEBA_PARAM) { inclusive = true }
                        }
                    },
                    onGuardadaEnTelefono = {
                        navController.navigate(Routes.PENDIENTES) {
                            popUpTo(Routes.REGISTRAR_PRUEBA_PARAM) { inclusive = true }
                        }
                    }
                )
            }
        }


        composable(
            route = Routes.CONFIRMACION_PRUEBA_PARAM,
            arguments = listOf(navArgument("idPrueba") { type = NavType.LongType })
        ) { backStackEntry ->
            val idPrueba = backStackEntry.arguments?.getLong("idPrueba") ?: 0L

            ConfirmacionPrueba(
                viewModel = viewModel { DetallePruebaViewModel(contenedor.pruebas, idPrueba) },
                onVerHistorial = { codigo ->
                    navController.navigate(Routes.historialEquipo(codigo)) {
                        popUpTo(Routes.CONFIRMACION_PRUEBA_PARAM) { inclusive = true }
                    }
                },
                onInicio = { navController.volverAlInicio() }
            )
        }


        composable(Routes.PROTOCOLOS) {
            Protocolos(
                viewModel = viewModel { ProtocolosViewModel(contenedor.protocolos) },
                onBackClick = { navController.popBackStack() },
                onProtocolClick = { numero -> navController.navigate(Routes.protocolo(numero)) },
                onCrearProtocoloClick = { navController.navigate(Routes.CREAR_PROTOCOLO) },
                puedeCrearProtocolos = rol?.puedeCrearProtocolos == true
            )
        }


        composable(Routes.CREAR_PROTOCOLO) {
            ConPermiso({ it.puedeCrearProtocolos }, "crear protocolos") {
                CrearProtocolo(
                    viewModel = viewModel { CrearProtocoloViewModel(contenedor.protocolos, contenedor.pruebas) },
                    onBackClick = { navController.popBackStack() },
                    onProtocoloGuardado = { navController.popBackStack() }
                )
            }
        }


        composable(
            route = Routes.PROTOCOLO_PARAM,
            arguments = listOf(navArgument("numero") { type = NavType.StringType })
        ) { backStackEntry ->
            val numeroProtocolo = backStackEntry.arguments?.getString("numero").orEmpty()

            DetalleProtocolo(
                viewModel = viewModel {
                    DetalleProtocoloViewModel(
                        contenedor.protocolos, contenedor.pruebas, numeroProtocolo, contenedor.sesion::usuarioActual
                    ) {
                        contenedor.usuarios.rolActual(contenedor.sesion)
                    }
                },
                onBackClick = { navController.popBackStack() },
                onPruebaClick = { id -> navController.navigate(Routes.detallePrueba(id)) }
            )
        }


        composable(
            route = Routes.HISTORIAL_EQUIPO_PARAM,
            arguments = listOf(navArgument("codigo") { type = NavType.StringType })
        ) { backStackEntry ->
            val codigoEquipo = backStackEntry.arguments?.getString("codigo").orEmpty()

            HistorialEquipo(
                viewModel = viewModel { HistorialEquipoViewModel(contenedor.pruebas, codigoEquipo) },
                onBackClick = { navController.popBackStack() },
                onPruebaClick = { idPrueba -> navController.navigate(Routes.detallePrueba(idPrueba)) }
            )
        }


        composable(
            route = Routes.DETALLE_PRUEBA_PARAM,
            arguments = listOf(navArgument("idPrueba") { type = NavType.LongType })
        ) { backStackEntry ->
            val idPrueba = backStackEntry.arguments?.getLong("idPrueba") ?: 0L

            DetallePrueba(
                idPrueba = idPrueba,
                viewModel = viewModel {
                    DetallePruebaViewModel(
                        contenedor.pruebas, idPrueba,
                        obtenerRol = { contenedor.usuarios.rolActual(contenedor.sesion) },
                        usuarioActual = contenedor.sesion::usuarioActual
                    )
                },
                onBackClick = { navController.popBackStack() }
            )
        }


        composable(Routes.PERFIL) {
            Perfil(
                viewModel = viewModel {
                    PerfilViewModel(contenedor.usuarios, contenedor.sesion, contenedor.pruebas, contenedor.protocolos)
                },
                onBackClick = { navController.popBackStack() },
                onSesionCerrada = {
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(0) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onEditarPerfilClick = { navController.navigate(Routes.EDITAR_PERFIL) },
                onCambiarContrasenaClick = { navController.navigate(Routes.CAMBIAR_CONTRASENA) },
                onPreguntaSeguridadClick = { navController.navigate(Routes.CONFIGURAR_PREGUNTA) },
                onUsuariosClick = { navController.navigate(Routes.USUARIOS) },
                modoTema = contenedor.ajustes.tema.collectAsStateWithLifecycle().value,
                onModoTemaChange = contenedor.ajustes::cambiarTema
            )
        }

        composable(Routes.USUARIOS) {
            // La propia pantalla muestra "Acceso restringido" si el rol no es administrador.
            Usuarios(
                viewModel = viewModel { UsuariosViewModel(contenedor.usuarios, contenedor.sesion) },
                onBackClick = { navController.popBackStack() },
                onEditarCuenta = { usuario -> navController.navigate(Routes.editarCuenta(usuario)) }
            )
        }

        composable(
            route = Routes.EDITAR_CUENTA_PARAM,
            arguments = listOf(navArgument("usuario") { type = NavType.StringType })
        ) { backStackEntry ->
            val usuario = backStackEntry.arguments?.getString("usuario").orEmpty()
            val context = LocalContext.current
            EditarCuenta(
                viewModel = viewModel { EditarCuentaViewModel(contenedor.usuarios, contenedor.sesion, usuario) },
                onVolverClick = { navController.popBackStack() },
                onGuardada = { debeIniciarSesion ->
                    if (debeIniciarSesion) {
                        Toast.makeText(context, "Inicia sesión con tus nuevos datos", Toast.LENGTH_LONG).show()
                        navController.navigate(Routes.LOGIN) { popUpTo(0) { inclusive = true } }
                    } else {
                        Toast.makeText(context, "Cuenta actualizada", Toast.LENGTH_SHORT).show()
                        navController.popBackStack()
                    }
                }
            )
        }

        composable(Routes.PENDIENTES) {
            PruebasPendientes(
                viewModel = viewModel {
                    PendientesViewModel(contenedor.pendientes, contenedor.envioPendientes, contenedor.sesion)
                },
                onVolverClick = { navController.popBackStack() }
            )
        }

        composable(Routes.EDITAR_PERFIL) {
            val context = LocalContext.current
            EditarPerfil(
                viewModel = viewModel { EditarPerfilViewModel(contenedor.usuarios, contenedor.sesion, contenedor.eliminarArchivo) },
                onVolverClick = { navController.popBackStack() },
                onPerfilGuardado = { navController.popBackStack() },
                onDebeIniciarSesion = {
                    Toast.makeText(context, "Inicia sesión con tu nuevo usuario", Toast.LENGTH_LONG).show()
                    navController.navigate(Routes.LOGIN) { popUpTo(0) { inclusive = true } }
                }
            )
        }

        composable(Routes.CAMBIAR_CONTRASENA) {
            CambiarContrasena(
                viewModel = viewModel { CambiarContrasenaViewModel(contenedor.usuarios, contenedor.sesion) },
                onVolverClick = { navController.popBackStack() },
                onContrasenaCambiada = { navController.popBackStack() }
            )
        }

        composable(Routes.CONFIGURAR_PREGUNTA) {
            ConfigurarPregunta(
                viewModel = viewModel { ConfigurarPreguntaViewModel(contenedor.usuarios, contenedor.sesion) },
                onVolverClick = { navController.popBackStack() },
                onPreguntaGuardada = { navController.popBackStack() }
            )
        }
    }
}


private fun NavHostController.volverAlInicio() {
    if (!popBackStack(Routes.HOME, inclusive = false)) {
        navigate(Routes.HOME) { launchSingleTop = true }
    }
}
