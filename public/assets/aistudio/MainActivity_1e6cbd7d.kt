package com.saiful.vipremote

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

private val Bg = Color(0xFF100C18)
private val Panel = Color(0xFF21182E)
private val Purple = Color(0xFF9855E8)
private val Lilac = Color(0xFFC7A4F5)
private val Muted = Color(0xFFB9ADC8)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppContextHolder.init(applicationContext)
        FirebaseSetup.initialize()
        setContent { AppRoot() }
    }
}

private fun cleanUsername(value: String) = value.trim().lowercase()

// Firebase Email/Password Auth has no native username provider.
// This app maps usernames to an internal alias. It is not a real email address.
private fun authAlias(username: String) = "${cleanUsername(username)}@saifulvip.example"

@Composable
private fun AppRoot() {
    val auth = remember { FirebaseAuth.getInstance() }
    val db = remember { FirebaseDatabase.getInstance().reference }
    var user by remember { mutableStateOf(auth.currentUser) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var targetUsername by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var incoming by remember { mutableStateOf(listOf<IncomingRequest>()) }
    val scope = rememberCoroutineScope()

    DisposableEffect(user?.uid) {
        val uid = user?.uid
        if (uid == null) {
            onDispose { }
        } else {
            val ref = db.child("requests").child(uid)
            val listener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    incoming = snapshot.children.mapNotNull { child ->
                        val id = child.key ?: return@mapNotNull null
                        val from = child.child("fromUsername").getValue(String::class.java) ?: "Unknown"
                        val state = child.child("status").getValue(String::class.java) ?: "pending"
                        if (state == "pending") IncomingRequest(id, from) else null
                    }
                }
                override fun onCancelled(error: DatabaseError) {}
            }
            ref.addValueEventListener(listener)
            onDispose { ref.removeEventListener(listener) }
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(primary = Purple, secondary = Lilac, background = Bg, surface = Panel)) {
        Surface(Modifier.fillMaxSize(), color = Bg) {
            if (user == null) {
                AuthScreen(
                    username, { username = it }, password, { password = it },
                    status, busy,
                    onLogin = {
                        scope.launch {
                            busy = true
                            status = ""
                            try {
                                auth.signInWithEmailAndPassword(authAlias(username), password).await()
                                user = auth.currentUser
                            } catch (e: Exception) {
                                status = e.message ?: "Login failed"
                            }
                            busy = false
                        }
                    },
                    onRegister = {
                        scope.launch {
                            val name = cleanUsername(username)
                            if (!name.matches(Regex("^[a-z0-9_]{3,20}$"))) {
                                status = "Username must be 3–20 characters (a-z, 0-9, underscore)."
                                return@launch
                            }
                            if (password.length < 8) {
                                status = "Password must be at least 8 characters."
                                return@launch
                            }
                            busy = true
                            status = ""
                            try {
                                val credential = auth.createUserWithEmailAndPassword(authAlias(name), password).await()
                                val uid = credential.user?.uid ?: error("Account creation failed")
                                val claimCommitted = claimUsername(db.child("usernameIndex").child(name), uid)
                                if (!claimCommitted) {
                                    credential.user?.delete()?.await()
                                    auth.signOut()
                                    error("That username is already taken.")
                                }
                                db.child("users").child(uid).setValue(
                                    mapOf("username" to name, "createdAt" to ServerValue.TIMESTAMP)
                                ).await()
                                user = auth.currentUser
                            } catch (e: Exception) {
                                status = e.message ?: "Registration failed"
                            }
                            busy = false
                        }
                    }
                )
            } else {
                Dashboard(
                    username = username.ifBlank { "Signed in" },
                    target = targetUsername,
                    onTargetChange = { targetUsername = it },
                    incoming = incoming,
                    status = status,
                    busy = busy,
                    onSendRequest = {
                        scope.launch {
                            busy = true
                            status = ""
                            try {
                                val target = cleanUsername(targetUsername)
                                require(target.matches(Regex("^[a-z0-9_]{3,20}$"))) { "Enter a valid username." }
                                val receiverUid = db.child("usernameIndex").child(target).get().await()
                                    .getValue(String::class.java) ?: error("Username not found.")
                                require(receiverUid != user?.uid) { "You cannot request yourself." }
                                val myName = db.child("users").child(user!!.uid!!).child("username")
                                    .get().await().getValue(String::class.java) ?: "user"
                                val request = db.child("requests").child(receiverUid).push()
                                request.setValue(
                                    mapOf(
                                        "fromUid" to user!!.uid,
                                        "fromUsername" to myName,
                                        "toUid" to receiverUid,
                                        "status" to "pending",
                                        "createdAt" to ServerValue.TIMESTAMP
                                    )
                                ).await()
                                status = "Request sent to @$target."
                            } catch (e: Exception) {
                                status = e.message ?: "Could not send request."
                            }
                            busy = false
                        }
                    },
                    onRespond = { request, accept ->
                        scope.launch {
                            try {
                                db.child("requests").child(user!!.uid!!).child(request.id)
                                    .child("status").setValue(if (accept) "accepted" else "rejected").await()
                                status = if (accept) "Request accepted. Screen sharing is not yet implemented." else "Request rejected."
                            } catch (e: Exception) {
                                status = e.message ?: "Could not update request."
                            }
                        }
                    },
                    onLogout = {
                        auth.signOut()
                        user = null
                        username = ""
                        password = ""
                        status = ""
                    }
                )
            }
        }
    }
}

private suspend fun claimUsername(ref: DatabaseReference, uid: String): Boolean =
    suspendCoroutine { continuation ->
        ref.runTransaction(object : Transaction.Handler {
            override fun doTransaction(currentData: MutableData): Transaction.Result {
                if (currentData.value != null) return Transaction.abort()
                currentData.value = uid
                return Transaction.success(currentData)
            }

            override fun onComplete(
                error: DatabaseError?,
                committed: Boolean,
                snapshot: DataSnapshot?
            ) {
                continuation.resume(error == null && committed)
            }
        })
    }

private data class IncomingRequest(val id: String, val fromUsername: String)

@Composable
private fun AuthScreen(
    username: String, onUsername: (String) -> Unit,
    password: String, onPassword: (String) -> Unit,
    status: String, busy: Boolean,
    onLogin: () -> Unit, onRegister: () -> Unit
) {
    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFF1C102B), Bg, Color(0xFF0B0910)))
        ).padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("SAIFUL VIP", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
            Text("REMOTE", color = Lilac, fontSize = 23.sp, fontWeight = FontWeight.Bold, letterSpacing = 5.sp)
            Spacer(Modifier.height(8.dp))
            Text("SECURE REMOTE SUPPORT", color = Muted, fontSize = 10.sp, letterSpacing = 2.sp)
            Spacer(Modifier.height(32.dp))
            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.padding(22.dp)) {
                    Text("Welcome", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("Sign in or create your username", color = Muted, fontSize = 13.sp)
                    Spacer(Modifier.height(20.dp))
                    OutlinedTextField(
                        value = username, onValueChange = onUsername, modifier = Modifier.fillMaxWidth(),
                        singleLine = true, label = { Text("Username") },
                        leadingIcon = { Icon(Icons.Default.Person, null) },
                        shape = RoundedCornerShape(14.dp), colors = fieldColors()
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = password, onValueChange = onPassword, modifier = Modifier.fillMaxWidth(),
                        singleLine = true, label = { Text("Password") },
                        leadingIcon = { Icon(Icons.Default.Lock, null) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        shape = RoundedCornerShape(14.dp), colors = fieldColors()
                    )
                    Spacer(Modifier.height(18.dp))
                    Button(onClick = onLogin, enabled = !busy, modifier = Modifier.fillMaxWidth().height(50.dp), colors = ButtonDefaults.buttonColors(containerColor = Purple)) {
                        Text(if (busy) "PLEASE WAIT..." else "SIGN IN", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(onClick = onRegister, enabled = !busy, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = Lilac)) {
                        Text("CREATE ACCOUNT")
                    }
                    if (status.isNotBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Text(status, color = Lilac, fontSize = 12.sp)
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Text("PRIVATE • CONSENT-BASED • SECURE", color = Muted, fontSize = 10.sp)
        }
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Purple, unfocusedBorderColor = Color(0xFF59466D),
    focusedLabelColor = Lilac, unfocusedLabelColor = Muted,
    focusedTextColor = Color.White, unfocusedTextColor = Color.White, cursorColor = Lilac
)

@Composable
private fun Dashboard(
    username: String, target: String, onTargetChange: (String) -> Unit,
    incoming: List<IncomingRequest>, status: String, busy: Boolean,
    onSendRequest: () -> Unit,
    onRespond: (IncomingRequest, Boolean) -> Unit,
    onLogout: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().background(Bg).verticalScroll(rememberScrollState()).padding(22.dp)
    ) {
        Text("SAIFUL VIP REMOTE", color = Lilac, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        Text("Dashboard", color = Color.White, fontSize = 29.sp, fontWeight = FontWeight.ExtraBold)
        Text("Welcome, $username", color = Muted)
        Spacer(Modifier.height(24.dp))
        Text("SEND CONNECTION REQUEST", color = Lilac, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        OutlinedTextField(
            value = target, onValueChange = onTargetChange, modifier = Modifier.fillMaxWidth(),
            label = { Text("Receiver username") }, singleLine = true, colors = fieldColors()
        )
        Button(onClick = onSendRequest, enabled = !busy, modifier = Modifier.fillMaxWidth().padding(top = 10.dp), colors = ButtonDefaults.buttonColors(containerColor = Purple)) {
            Text("SEND REQUEST")
        }
        Spacer(Modifier.height(24.dp))
        Text("INCOMING REQUESTS", color = Lilac, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        if (incoming.isEmpty()) {
            Text("No pending requests.", color = Muted, modifier = Modifier.padding(vertical = 14.dp))
        } else {
            incoming.forEach { request ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    colors = CardDefaults.cardColors(containerColor = Panel),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(Modifier.padding(15.dp)) {
                        Text("@${request.fromUsername} wants to connect", color = Color.White, fontWeight = FontWeight.SemiBold)
                        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onRespond(request, true) }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF238B58))) { Text("ACCEPT") }
                            Button(onClick = { onRespond(request, false) }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8D3445))) { Text("REJECT") }
                        }
                    }
                }
            }
        }
        if (status.isNotBlank()) {
            Spacer(Modifier.height(14.dp))
            Text(status, color = Lilac, fontSize = 12.sp)
        }
        Spacer(Modifier.height(24.dp))
        Text("Screen sharing and remote actions are not included in this build yet.", color = Muted, fontSize = 12.sp)
        Text("An accepted request does not silently start screen capture.", color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(20.dp))
        OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.outlinedButtonColors(contentColor = Lilac)) {
            Text("LOG OUT")
        }
    }
}
