package com.example.nanntyou

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nanntyou.ui.theme.NanntyouTheme
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import java.util.UUID

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        
        try {
            FirebaseApp.initializeApp(this)
        } catch (e: Exception) {
            e.printStackTrace()
        }

        setContent {
            NanntyouTheme {
                MainScreen()
            }
        }
    }
}

fun triggerVibration(context: Context) {
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            val vibrator = vibratorManager.defaultVibrator
            vibrator.vibrate(VibrationEffect.createOneShot(300, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(300, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(300)
            }
        }
    } catch (e: Exception) {
        e.printStackTrace()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen() {
    var sessionId by remember { mutableStateOf(UUID.randomUUID().toString().take(8)) }
    val webUrl = "https://qr-chat-app555.web.app/partner.html?session=$sessionId"

    var transcripts by remember { mutableStateOf(listOf<Map<String, String>>()) }
    var inputMessage by remember { mutableStateOf("") }
    var selectedTab by remember { mutableIntStateOf(1) } // Default to QR code tab (1) as base screen
    var isFirebaseConnected by remember { mutableStateOf(false) }
    var isPartnerConnected by remember { mutableStateOf(false) }

    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val context = LocalContext.current

    // Firestore listener
    DisposableEffect(sessionId) {
        var listener: com.google.firebase.firestore.ListenerRegistration? = null
        try {
            if (FirebaseApp.getApps(context).isNotEmpty()) {
                val db = FirebaseFirestore.getInstance()
                listener = db.collection("sessions").document(sessionId)
                    .addSnapshotListener { snapshot, e ->
                        if (e != null) {
                            isFirebaseConnected = false
                            return@addSnapshotListener
                        }
                        if (snapshot != null && snapshot.exists()) {
                            isFirebaseConnected = true
                            @Suppress("UNCHECKED_CAST")
                            val rawList = snapshot.get("transcripts") as? List<Any>
                            if (rawList != null) {
                                val newList = rawList.map { item ->
                                    when (item) {
                                        is String -> mapOf("sender" to "partner", "text" to item)
                                        is Map<*, *> -> mapOf("sender" to (item["sender"] as? String ?: "partner"), "text" to (item["text"] as? String ?: ""))
                                        else -> mapOf("sender" to "partner", "text" to item.toString())
                                    }
                                }
                                if (newList.size > transcripts.size) {
                                    triggerVibration(context)
                                    isPartnerConnected = true
                                    selectedTab = 0
                                }
                                transcripts = newList
                                coroutineScope.launch {
                                    if (newList.isNotEmpty()) {
                                        listState.animateScrollToItem(newList.size - 1)
                                    }
                                }
                            }
                        }
                    }
            } else {
                isFirebaseConnected = false
            }
        } catch (_: Exception) {
            isFirebaseConnected = false
        }

        onDispose {
            listener?.remove()
        }
    }

    fun sendMessage(text: String) {
        if (text.isBlank()) return
        val newMessage = mapOf("sender" to "host", "text" to text)
        val updatedList = transcripts + newMessage
        transcripts = updatedList
        inputMessage = ""

        try {
            if (FirebaseApp.getApps(context).isNotEmpty()) {
                FirebaseFirestore.getInstance().collection("sessions").document(sessionId)
                    .set(mapOf("transcripts" to updatedList))
            }
        } catch (_: Exception) {}

        coroutineScope.launch {
            if (updatedList.isNotEmpty()) {
                listState.animateScrollToItem(updatedList.size - 1)
            }
        }
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    icon = { Icon(Icons.Default.Info, contentDescription = null) },
                    label = { Text("チャット") },
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 }
                )
                NavigationBarItem(
                    icon = { Icon(Icons.Default.Share, contentDescription = null) },
                    label = { Text("QRコード") },
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color(0xFFF4F6F9))
        ) {
            when (selectedTab) {
                0 -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isPartnerConnected) "相手が参加しました" else "相手の参加を待っています…",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1A237E)
                            )
                            OutlinedButton(
                                onClick = {
                                    sessionId = UUID.randomUUID().toString().take(8)
                                    transcripts = emptyList()
                                    isPartnerConnected = false
                                    selectedTab = 1
                                },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFD32F2F)),
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Text("終了")
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White)
                                .padding(12.dp)
                        ) {
                            if (transcripts.isEmpty()) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "まだメッセージはありません。\n相手が話すか、メッセージを送るとここに表示されます。",
                                        color = Color.Gray,
                                        fontSize = 16.sp
                                    )
                                }
                            } else {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(transcripts) { msg ->
                                        val isHost = msg["sender"] == "host"
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = if (isHost) Arrangement.End else Arrangement.Start
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .widthIn(max = 280.dp)
                                                    .clip(RoundedCornerShape(16.dp))
                                                    .background(if (isHost) Color(0xFF1565C0) else Color(0xFFE0E0E0))
                                                    .padding(12.dp)
                                            ) {
                                                Text(
                                                    text = msg["text"] ?: "",
                                                    color = if (isHost) Color.White else Color.Black,
                                                    fontSize = 18.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = inputMessage,
                                onValueChange = { inputMessage = it },
                                placeholder = { Text("メッセージを入力") },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(24.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = Color.White,
                                    unfocusedContainerColor = Color.White
                                )
                            )
                            Button(
                                onClick = { sendMessage(inputMessage) },
                                shape = RoundedCornerShape(24.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0)),
                                modifier = Modifier.height(56.dp)
                            ) {
                                Text("送信", fontSize = 16.sp)
                            }
                        }
                    }
                }
                1 -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "QRチャット",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1A237E),
                            modifier = Modifier.padding(top = 8.dp)
                        )

                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = Color(0xFFFFF3D6)
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "私は耳が聞こえにくいため、スマホを通じて文字で会話させてください。QRコードを読み取ると、アプリを入れなくてもWeb上でチャット画面が開き、連絡先を交換することなく会話できます。ぜひご協力いただけませんか。",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF333333),
                                modifier = Modifier.padding(16.dp)
                            )
                        }

                        val qrBitmap = remember(webUrl) {
                            QRCodeHelper.generateQRCodeBitmap(webUrl, 600, 600)
                        }

                        if (qrBitmap != null) {
                            Card(
                                elevation = CardDefaults.cardElevation(4.dp),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                modifier = Modifier
                                    .clickable {
                                        try {
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(webUrl))
                                            context.startActivity(intent)
                                        } catch (e: Exception) {
                                            e.printStackTrace()
                                        }
                                    }
                            ) {
                                Image(
                                    bitmap = qrBitmap.asImageBitmap(),
                                    contentDescription = "接続用QRコード",
                                    modifier = Modifier.size(240.dp).padding(12.dp)
                                )
                            }
                        } else {
                            Text("QRコード生成失敗", color = MaterialTheme.colorScheme.error)
                        }

                        Text(
                            text = "相手の読み取りを待っています…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF555555),
                            fontWeight = FontWeight.Medium
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    sessionId = UUID.randomUUID().toString().take(8)
                                    transcripts = emptyList()
                                    isPartnerConnected = false
                                    triggerVibration(context)
                                },
                                shape = RoundedCornerShape(20.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF455A64)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("QR更新")
                            }

                            Button(
                                onClick = {
                                    val testMsg = mapOf("sender" to "partner", "text" to "はい、どうされましたか？")
                                    transcripts = transcripts + testMsg
                                    isPartnerConnected = true
                                    triggerVibration(context)
                                    selectedTab = 0
                                },
                                shape = RoundedCornerShape(20.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("テスト受信")
                            }
                        }
                    }
                }
            }
        }
    }
}
