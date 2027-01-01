Haz estos tres cambios en la app Android. No cambies nada más y no publiques ni subas nada a GitHub.

1. NOMBRE: el nombre visible de la app debe ser "very NAILS" en todos los sitios donde todavía diga "BELFOSA NAILS" o "Belfosa Nails", incluido el archivo pwa/legal/privacidad.html. No cambies el applicationId, los nombres de las bases de datos, el formato de los respaldos ni los nombres personalizados que ya guardó cada usuario. Acabo de traer los cambios de GitHub y BelfosaViewModel.kt quedó con la versión de GitHub: conserva su sincronización (syncMutex, syncWithCloud, uploadPending) y NO recuperes la anterior. Ahí se perdió la función migrateLegacyBusinessNameIfNeeded que tú habías creado: vuelve a añadirla, adaptada a la sincronización nueva, para que un nombre antiguo por defecto pase a "very NAILS" sin tocar nombres personalizados.

2. ELIMINAR CUENTA: aplica exactamente el parche de abajo. Añade "Eliminar mi cuenta y mis datos" en Configuración. El orden es obligatorio: confirmar con Google, borrar la nube, borrar el teléfono y por último el acceso. Si falla la nube, no se toca el teléfono.

3. POLÍTICA: el parche también actualiza pwa/legal/privacidad.html, que la app muestra desde assets. No resumas ni reescribas ese texto.

Al terminar, compila, ejecuta las pruebas unitarias (incluidas BelfosaPrivacyPolicyTest y BelfosaDeleteAccountTest) y dime el resultado real de cada una.

```diff
diff --git a/app/src/main/java/com/example/MainActivity.kt b/app/src/main/java/com/example/MainActivity.kt
index 3731ba1..01965ba 100644
--- a/app/src/main/java/com/example/MainActivity.kt
+++ b/app/src/main/java/com/example/MainActivity.kt
@@ -2,6 +2,8 @@ package com.example
 
 import android.content.Context
 import android.os.Bundle
+import android.util.Log
+import android.widget.Toast
 import androidx.activity.ComponentActivity
 import androidx.activity.compose.rememberLauncherForActivityResult
 import androidx.activity.compose.setContent
@@ -17,13 +19,17 @@ import androidx.compose.foundation.layout.WindowInsets
 import androidx.compose.foundation.layout.WindowInsetsSides
 import androidx.compose.foundation.layout.fillMaxHeight
 import androidx.compose.foundation.layout.fillMaxSize
+import androidx.compose.foundation.layout.fillMaxWidth
 import androidx.compose.foundation.layout.only
 import androidx.compose.foundation.layout.padding
 import androidx.compose.foundation.layout.safeDrawing
 import androidx.compose.foundation.layout.windowInsetsPadding
+import androidx.compose.material3.AlertDialog
+import androidx.compose.material3.LinearProgressIndicator
 import androidx.compose.material3.Scaffold
 import androidx.compose.material3.SnackbarHost
 import androidx.compose.material3.SnackbarHostState
+import androidx.compose.material3.Text
 import androidx.compose.runtime.Composable
 import androidx.compose.runtime.LaunchedEffect
 import androidx.compose.runtime.getValue
@@ -36,6 +42,7 @@ import androidx.compose.runtime.setValue
 import androidx.compose.ui.Modifier
 import androidx.compose.ui.platform.LocalContext
 import androidx.compose.ui.unit.dp
+import androidx.credentials.ClearCredentialStateRequest
 import androidx.credentials.CredentialManager
 import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
 import androidx.lifecycle.compose.collectAsStateWithLifecycle
@@ -73,6 +80,8 @@ import com.example.ui.screens.NuevaCitaScreen
 import com.example.ui.screens.PrivacidadScreen
 import com.example.ui.screens.ServiciosScreen
 import com.example.ui.screens.SplashScreen
+import com.example.ui.screens.onGoogleSignInClicked
+import com.example.ui.screens.reauthenticateCurrentUser
 import com.example.ui.screens.signOutGoogle
 import com.example.ui.theme.BelfosaNailsTheme
 import com.example.ui.theme.LightSurface
@@ -83,6 +92,7 @@ import com.google.firebase.auth.FirebaseAuth
 import com.google.firebase.auth.FirebaseUser
 import com.google.firebase.auth.auth
 import com.google.firebase.firestore.FirebaseFirestore
+import kotlinx.coroutines.Dispatchers
 import kotlinx.coroutines.NonCancellable
 import kotlinx.coroutines.channels.awaitClose
 import kotlinx.coroutines.flow.Flow
@@ -92,6 +102,7 @@ import java.text.SimpleDateFormat
 import java.util.Date
 import java.util.Locale
 import kotlinx.coroutines.launch
+import kotlinx.coroutines.tasks.await
 import kotlinx.coroutines.withContext
 
 private fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
@@ -197,6 +208,58 @@ private fun BelfosaAppRoot(
     val scope = rememberCoroutineScope()
     val credentialManager = remember(context) { CredentialManager.create(context) }
     var showDemoCleanupDialog by remember { mutableStateOf(false) }
+    var isDeletingAccount by remember { mutableStateOf(false) }
+
+    fun deleteAccount() {
+        val user = Firebase.auth.currentUser ?: return
+        if (!uiState.isOnline) {
+            vm.showMessage("Necesitas conexión a internet para eliminar tu cuenta.")
+            return
+        }
+        onGoogleSignInClicked(
+            context = context,
+            credentialManager = credentialManager,
+            authenticate = ::reauthenticateCurrentUser,
+            onAuthError = vm::showMessage,
+            scope = scope,
+            onAuthSuccess = {
+                isDeletingAccount = true
+                scope.launch {
+                    // Deleting the login removes this screen, and the cleanup must still finish.
+                    withContext(NonCancellable) {
+                        val result = vm.deleteAccount {
+                            withContext(Dispatchers.IO) {
+                                BelfosaDatabase.getInstance(context, user.uid).clearAllTables()
+                                File(context.filesDir, "backups").deleteRecursively()
+                            }
+                            context.getSharedPreferences("salon_display_prefs", Context.MODE_PRIVATE)
+                                .edit().clear().apply()
+                            // Without this, Google could sign in again by itself and create a new account.
+                            runCatching { credentialManager.clearCredentialState(ClearCredentialStateRequest()) }
+                            user.delete().await()
+                        }
+                        isDeletingAccount = false
+                        if (result.isFailure) {
+                            Log.e("DeleteAccount", "Account deletion failed", result.exceptionOrNull())
+                            vm.showMessage("No se pudo completar el borrado. Revisa tu conexión y vuelve a intentarlo.")
+                        } else {
+                            Toast.makeText(context.applicationContext, "Tu cuenta y tus datos se eliminaron.", Toast.LENGTH_LONG).show()
+                        }
+                    }
+                }
+            }
+        )
+    }
+
+    if (isDeletingAccount) {
+        AlertDialog(
+            onDismissRequest = {},
+            confirmButton = {},
+            containerColor = LightSurface,
+            title = { Text("Eliminando tu cuenta…") },
+            text = { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
+        )
+    }
 
     val exportLauncher = rememberLauncherForActivityResult(
         contract = ActivityResultContracts.CreateDocument("application/json")
@@ -566,6 +629,7 @@ private fun BelfosaAppRoot(
                         isDarkTheme = isDarkTheme,
                         onSetDarkTheme = onSetDarkTheme,
                         onOpenPrivacy = { navController.navigate(Routes.PRIVACIDAD) },
+                        onDeleteAccount = ::deleteAccount,
                         onBack = { navController.popBackStack() }
                     )
                 }
diff --git a/app/src/main/java/com/example/data/FirestoreSyncRepository.kt b/app/src/main/java/com/example/data/FirestoreSyncRepository.kt
index 4828bea..66b8a1e 100644
--- a/app/src/main/java/com/example/data/FirestoreSyncRepository.kt
+++ b/app/src/main/java/com/example/data/FirestoreSyncRepository.kt
@@ -221,6 +221,36 @@ class FirestoreSyncRepository(
         }
     }
 
+    /**
+     * Deletes every cloud record of [uid]. Transactions fail when offline, so success means the
+     * server really deleted them; if it stops halfway, calling it again deletes the rest.
+     */
+    suspend fun deleteAll(uid: String): Result<Unit> {
+        return try {
+            listOf(SyncKind.CLIENTS, SyncKind.SERVICES, SyncKind.APPOINTMENTS, SyncKind.TIME_BLOCKS, SyncKind.SETTINGS)
+                .flatMap { kind -> userRoot(uid).collection(kind).get(Source.SERVER).await().documents }
+                .chunked(400) // Firestore accepts up to 500 writes per transaction.
+                .forEach { docs ->
+                    db.runTransaction { tx ->
+                        docs.forEach { tx.delete(it.reference) }
+                        true
+                    }.await()
+                }
+            Result.success(Unit)
+        } catch (e: CancellationException) {
+            throw e
+        } catch (e: Exception) {
+            handleFirestoreError(e, OperationType.DELETE, "users/$uid")
+            Result.failure(e)
+        }
+    }
+
+    /** Removes the copy Firestore keeps on this phone. The repository cannot be used afterwards. */
+    suspend fun clearPhoneCache() {
+        db.terminate().await()
+        db.clearPersistence().await()
+    }
+
     private fun Throwable.findFirestoreError(): FirebaseFirestoreException? =
         generateSequence(this) { it.cause }
             .filterIsInstance<FirebaseFirestoreException>()
diff --git a/app/src/main/java/com/example/ui/screens/AuthScreen.kt b/app/src/main/java/com/example/ui/screens/AuthScreen.kt
index b3e08c2..9efbf2a 100644
--- a/app/src/main/java/com/example/ui/screens/AuthScreen.kt
+++ b/app/src/main/java/com/example/ui/screens/AuthScreen.kt
@@ -74,6 +74,8 @@ import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
 import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
 import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
 import com.google.firebase.Firebase
+import com.google.firebase.auth.AuthCredential
+import com.google.firebase.auth.FirebaseAuthException
 import com.google.firebase.auth.GoogleAuthProvider
 import com.google.firebase.auth.auth
 import kotlinx.coroutines.CancellationException
@@ -142,7 +144,8 @@ fun onGoogleSignInClicked(
     onAuthSuccess: () -> Unit,
     onAuthError: (String) -> Unit,
     scope: CoroutineScope,
-    onAuthCancelled: () -> Unit = {}
+    onAuthCancelled: () -> Unit = {},
+    authenticate: suspend (AuthCredential) -> Unit = { Firebase.auth.signInWithCredential(it).await() }
 ) {
     val activity = context.findActivity() ?: run {
         onAuthError("No se pudo abrir el inicio de sesión de Google en este contexto.")
@@ -163,7 +166,7 @@ fun onGoogleSignInClicked(
             val cred = credentialManager.getCredential(activity, request).credential
             if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                 val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
-                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
+                authenticate(GoogleAuthProvider.getCredential(token, null))
                 onAuthSuccess()
             } else {
                 onAuthError("Tipo de credencial inesperado.")
@@ -180,6 +183,17 @@ fun onGoogleSignInClicked(
     }
 }
 
+/** Firebase only deletes an account after a recent sign-in, and this also confirms who is asking. */
+suspend fun reauthenticateCurrentUser(credential: AuthCredential) {
+    val user = checkNotNull(Firebase.auth.currentUser) { "No hay una cuenta conectada." }
+    try {
+        user.reauthenticate(credential).await()
+    } catch (e: FirebaseAuthException) {
+        if (e.errorCode != "ERROR_USER_MISMATCH") throw e
+        throw IllegalStateException("Elige la misma cuenta que usas en la app. No se ha borrado nada.", e)
+    }
+}
+
 fun signOutGoogle(
     credentialManager: CredentialManager,
     scope: CoroutineScope,
diff --git a/app/src/main/java/com/example/ui/screens/ConfiguracionScreen.kt b/app/src/main/java/com/example/ui/screens/ConfiguracionScreen.kt
index 3159a72..19ef38d 100644
--- a/app/src/main/java/com/example/ui/screens/ConfiguracionScreen.kt
+++ b/app/src/main/java/com/example/ui/screens/ConfiguracionScreen.kt
@@ -68,6 +68,7 @@ import com.example.ui.theme.LightPrimary
 import com.example.ui.theme.LightPrimaryContainer
 import com.example.ui.theme.LightSurface
 import com.example.ui.theme.LightSurfaceContainerLow
+import com.example.ui.theme.Ocupado
 import com.example.ui.theme.OcupadoContainer
 import com.example.ui.theme.OnDisponibleContainer
 import com.example.ui.theme.OnFueraHorario
@@ -95,10 +96,12 @@ fun ConfiguracionScreen(
     isDarkTheme: Boolean = false,
     onSetDarkTheme: (Boolean) -> Unit = {},
     onOpenPrivacy: () -> Unit = {},
+    onDeleteAccount: () -> Unit = {},
     onBack: () -> Unit
 ) {
     var showPinDialog by remember { mutableStateOf(false) }
     var showSignOutDialog by remember { mutableStateOf(false) }
+    var showDeleteAccountDialog by remember { mutableStateOf(false) }
     var businessNameDraft by rememberSaveable { mutableStateOf(settings.businessName) }
     var businessNameError by remember { mutableStateOf<String?>(null) }
     var businessNameSuccess by remember { mutableStateOf<String?>(null) }
@@ -507,6 +510,18 @@ fun ConfiguracionScreen(
                                         Text("Cerrar sesión", style = MaterialTheme.typography.labelMedium, color = LightPrimary)
                                     }
                                 }
+                                HorizontalDivider(thickness = 1.dp, color = LightOutlineVariant)
+                                SettingRow(
+                                    label = "Eliminar mi cuenta y mis datos",
+                                    subtitle = "Borra la nube, este teléfono y el acceso"
+                                ) {
+                                    TextButton(
+                                        onClick = { showDeleteAccountDialog = true },
+                                        modifier = Modifier.testTag("settings_delete_account_button")
+                                    ) {
+                                        Text("Eliminar", style = MaterialTheme.typography.labelMedium, color = Ocupado)
+                                    }
+                                }
                             }
                         }
                     }
@@ -636,6 +651,40 @@ fun ConfiguracionScreen(
         )
     }
 
+    if (showDeleteAccountDialog) {
+        AlertDialog(
+            onDismissRequest = { showDeleteAccountDialog = false },
+            containerColor = LightSurface,
+            title = { Text("¿Eliminar tu cuenta?", style = MaterialTheme.typography.headlineMedium) },
+            text = {
+                Text(
+                    text = "Se borrarán para siempre las clientas, citas, servicios, ingresos y ajustes de $userEmail, en la nube y en este teléfono. No se puede deshacer.\n\nSi quieres conservar una copia, cancela y usa primero «Exportar». Para continuar, Google te pedirá confirmar tu cuenta.",
+                    style = MaterialTheme.typography.bodyMedium,
+                    color = MaterialTheme.colorScheme.onSurfaceVariant
+                )
+            },
+            confirmButton = {
+                Button(
+                    onClick = {
+                        showDeleteAccountDialog = false
+                        onDeleteAccount()
+                    },
+                    shape = CircleShape,
+                    colors = ButtonDefaults.buttonColors(
+                        containerColor = OcupadoContainer,
+                        contentColor = OnOcupadoContainer
+                    ),
+                    modifier = Modifier.testTag("confirm_delete_account_button")
+                ) {
+                    Text("Eliminar todo")
+                }
+            },
+            dismissButton = {
+                TextButton(onClick = { showDeleteAccountDialog = false }) { Text("Cancelar", color = LightPrimary) }
+            }
+        )
+    }
+
     if (showSignOutDialog) {
         AlertDialog(
             onDismissRequest = { showSignOutDialog = false },
diff --git a/app/src/main/java/com/example/viewmodel/BelfosaViewModel.kt b/app/src/main/java/com/example/viewmodel/BelfosaViewModel.kt
index 4e74818..acc2b86 100644
--- a/app/src/main/java/com/example/viewmodel/BelfosaViewModel.kt
+++ b/app/src/main/java/com/example/viewmodel/BelfosaViewModel.kt
@@ -27,6 +27,7 @@ import java.text.SimpleDateFormat
 import java.util.Date
 import java.util.Locale
 import kotlinx.coroutines.CancellationException
+import kotlinx.coroutines.cancel
 import kotlinx.coroutines.Job
 import kotlinx.coroutines.flow.MutableStateFlow
 import kotlinx.coroutines.flow.SharingStarted
@@ -704,6 +705,30 @@ class BelfosaViewModel(
         hasCloudCopy = false
     }
 
+    /**
+     * Deletes the cloud data and then runs [deletePhoneDataAndLogin]. The login goes last because
+     * without it the cloud rejects the deletion. Syncing stays blocked so nothing is uploaded again.
+     */
+    suspend fun deleteAccount(deletePhoneDataAndLogin: suspend () -> Unit): Result<Unit> {
+        val sync = firestoreSync
+        val uid = currentUserId
+        if (sync == null || uid.isNullOrBlank()) {
+            return Result.failure(IllegalStateException("No hay una cuenta conectada."))
+        }
+        stopCloudListeners()
+        return syncMutex.withLock {
+            sync.deleteAll(uid).mapCatching {
+                hasCloudCopy = false
+                deletePhoneDataAndLogin()
+                // This model outlives the session; stop it so it never syncs the deleted account.
+                viewModelScope.cancel()
+                runCatching { sync.clearPhoneCache() }
+                    .onFailure { Log.w("BelfosaVM", "Could not clear the Firestore cache", it) }
+                Unit
+            }
+        }
+    }
+
     fun exportBackupJson(): String {
         val current = uiState.value
         return BackupManager.exportToJson(
diff --git a/app/src/test/java/com/example/BelfosaDeleteAccountTest.kt b/app/src/test/java/com/example/BelfosaDeleteAccountTest.kt
new file mode 100644
index 0000000..fb3da35
--- /dev/null
+++ b/app/src/test/java/com/example/BelfosaDeleteAccountTest.kt
@@ -0,0 +1,33 @@
+package com.example
+
+import android.content.Context
+import androidx.room.Room
+import androidx.test.core.app.ApplicationProvider
+import com.example.data.BelfosaDatabase
+import com.example.data.BelfosaRepository
+import com.example.viewmodel.BelfosaViewModel
+import kotlinx.coroutines.runBlocking
+import org.junit.Assert.assertFalse
+import org.junit.Assert.assertTrue
+import org.junit.Test
+import org.junit.runner.RunWith
+import org.robolectric.RobolectricTestRunner
+import org.robolectric.annotation.Config
+
+@RunWith(RobolectricTestRunner::class)
+@Config(sdk = [36])
+class BelfosaDeleteAccountTest {
+
+    @Test
+    fun `phone data and login are kept when the cloud cannot be deleted`() = runBlocking {
+        val context = ApplicationProvider.getApplicationContext<Context>()
+        val db = Room.inMemoryDatabaseBuilder(context, BelfosaDatabase::class.java).build()
+        val vm = BelfosaViewModel(repository = BelfosaRepository(db.dao()), firestoreSync = null)
+        var phoneDeleted = false
+
+        val result = vm.deleteAccount { phoneDeleted = true }
+
+        assertTrue(result.isFailure)
+        assertFalse(phoneDeleted)
+    }
+}
diff --git a/pwa/legal/privacidad.html b/pwa/legal/privacidad.html
index f76f9b1..0dcb684 100644
--- a/pwa/legal/privacidad.html
+++ b/pwa/legal/privacidad.html
@@ -57,14 +57,20 @@
   <p>Los datos viajan cifrados entre la app y Google. En la nube, las reglas de acceso solo permiten que cada cuenta lea y modifique sus propios datos. El PIN evita que otra persona abra la agenda en tu teléfono. Ningún sistema es totalmente seguro, por lo que recomendamos proteger también el teléfono con bloqueo de pantalla.</p>
 
   <h2>5. Cuánto tiempo los conservamos</h2>
-  <p>Conservamos los datos en la nube mientras tengas la cuenta o hasta que pidas borrarlos. Una clienta que tiene citas registradas se archiva en lugar de borrarse, para mantener el historial; si quieres eliminarla por completo, escríbenos.</p>
+  <p>Conservamos los datos en la nube mientras tengas la cuenta o hasta que pidas borrarlos. Una clienta que tiene citas registradas se archiva en lugar de borrarse, para mantener el historial; si quieres eliminar solo a esa clienta por completo, escríbenos.</p>
 
   <h2 id="eliminar">6. Cómo eliminar tu cuenta y tus datos</h2>
-  <ol>
-    <li>Escribe a <a href="mailto:xdjpao@gmail.com?subject=Eliminar%20cuenta%20BELFOSA%20NAILS">xdjpao@gmail.com</a> desde el correo de la cuenta que usas en la app, con el asunto «Eliminar cuenta BELFOSA NAILS». También puedes pedir que borremos solo una parte de los datos.</li>
-    <li>Borraremos tu cuenta de la app y los datos asociados en la nube en un plazo máximo de 30 días. Las copias internas de Google pueden tardar algo más en desaparecer.</li>
-    <li>Para borrar la copia del teléfono, desinstala la app o borra sus datos en los ajustes de Android.</li>
-  </ol>
+  <ul>
+    <li><strong>Desde la app:</strong> entra en Configuración, pulsa «Eliminar mi cuenta y mis datos» y confirma con tu cuenta de Google. Se borran al momento tus datos en la nube, la copia de ese teléfono y tu acceso a la app. No se puede deshacer.</li>
+    <li><strong>Sin la app:</strong> escribe a <a href="mailto:xdjpao@gmail.com?subject=Eliminar%20cuenta%20BELFOSA%20NAILS">xdjpao@gmail.com</a> desde el correo de la cuenta que usas en la app, con el asunto «Eliminar cuenta BELFOSA NAILS». Borraremos tu cuenta y los datos en la nube en un plazo máximo de 30 días. También puedes pedir que borremos solo una parte.</li>
+  </ul>
+  <p>Estas copias no se borran con los pasos anteriores:</p>
+  <ul>
+    <li>La copia de otros teléfonos donde usaste la app, o de este si lo pediste por correo: desinstala la app o borra sus datos en los ajustes de Android.</li>
+    <li>La copia de seguridad de Android en tu cuenta de Google: puedes borrarla desde Google Drive o los ajustes del teléfono.</li>
+    <li>Los respaldos JSON que exportaste y los mensajes que enviaste por WhatsApp.</li>
+    <li>Las copias internas de Google, que pueden tardar algo más en desaparecer.</li>
+  </ul>
   <p>Tu cuenta de Google no se elimina: solo su vínculo con esta app.</p>
 
   <h2>7. Tus derechos</h2>
```
