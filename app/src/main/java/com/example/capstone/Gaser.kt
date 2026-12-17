package com.example.capstone

import android.content.Context
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import com.example.capstone.ui.theme.CapstoneTheme
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.WriteBatch
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import java.util.Date

data class FamilyMember(
    val id: String,
    val name: String,
    val email: String,
    val joinDate: String,
    val role: String
)


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Gaser(paddingValues: PaddingValues, navController: NavHostController) {
    var selectedTabIndex by rememberSaveable { mutableStateOf(0) }
    val tabs = listOf("Family", "Join to Family", "Invitation Code")





    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Ev Güvenliği – Aile Yönetimi") },

                )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(selectedTabIndex = selectedTabIndex) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        text = { Text(title) },
                        selected = selectedTabIndex == index,
                        onClick = { selectedTabIndex = index },
                        icon = {
                            Icon(
                                imageVector = when (index) {
                                    0 -> Icons.Default.Home
                                    1 -> Icons.Default.Person
                                    else -> Icons.Default.Key
                                },
                                contentDescription = title
                            )
                        }
                    )
                }
            }

            when (selectedTabIndex) {
                0 -> FamilyMemberListScreen(navController)
                1 -> JoinWithInviteCodeScreen(navController)
                2 -> InviteGenerationScreen(navController)
            }
        }
    }
}

@Composable
fun InviteGenerationScreen(navController: NavHostController) {
    val context = LocalContext.current
    val firestore = Firebase.firestore
    val currentUser = FirebaseAuth.getInstance().currentUser

    var inviteCode by remember { mutableStateOf<String?>(null) }
    var isGenerating by remember { mutableStateOf(false) }
    var inFamily by remember { mutableStateOf(false) }

    // Watch inFamily; the listener is removed when the screen is left
    DisposableEffect(currentUser?.uid) {
        val registration = currentUser?.uid?.let { uid ->
            firestore.collection("UsersTest").document(uid)
                .addSnapshotListener { snapshot, _ ->
                    inFamily = snapshot?.getBoolean("inFamily") == true
                }
        }
        onDispose { registration?.remove() }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Button(
            onClick = {
                if (!inFamily) {
                    Toast.makeText(context, "First create a family", Toast.LENGTH_SHORT).show()
                    return@Button
                }
                if (currentUser == null) {
                    Toast.makeText(context, "Giriş yapılmamış!", Toast.LENGTH_SHORT).show()
                } else {
                    isGenerating = true
                    val userId = currentUser.uid
                    firestore.collection("UsersTest").document(userId).get()
                        .addOnSuccessListener { userDoc ->
                            val familyId = userDoc.getString("familyId")
                                ?: run {
                                    Toast.makeText(context, "Aile ID alınamadı", Toast.LENGTH_SHORT)
                                        .show()
                                    isGenerating = false
                                    return@addOnSuccessListener
                                }
                            run {
                                val code = (100000..999999).random().toString()
                                inviteCode = code
                                firestore.collection("invites")
                                    .add(
                                        mapOf(
                                            "code" to code,
                                            "createdAt" to FieldValue.serverTimestamp(),
                                            "isUsed" to false,
                                            "familyId" to familyId,
                                            "inviterId" to userId
                                        )
                                    )
                                    .addOnSuccessListener {
                                        Toast.makeText(
                                            context,
                                            "Code generated: $code",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        isGenerating = false
                                    }
                                    .addOnFailureListener {
                                        Toast.makeText(
                                            context,
                                            "Could not generate code",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        isGenerating = false
                                    }
                            }
                        }
                        .addOnFailureListener {
                            Toast.makeText(
                                context,
                                "Kullanıcı verisi alınamadı",
                                Toast.LENGTH_SHORT
                            ).show()
                            isGenerating = false
                        }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !isGenerating,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary
            )
        ) {
            if (isGenerating) CircularProgressIndicator(
                modifier = Modifier
                    .size(20.dp)
                    .padding(end = 8.dp)
            )
            Text("Generate Invitation Code")
        }
//        HardwareCommandButtons()

        Spacer(modifier = Modifier.height(16.dp))

        inviteCode?.let { code ->
            val clipboard = LocalClipboardManager.current
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Code: $code", style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = {
                    clipboard.setText(AnnotatedString(code))
                    Toast.makeText(context, "Code coppied", Toast.LENGTH_SHORT).show()
                }) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy")
                }
            }
        }

    }
}

//@Composable
//fun HardwareCommandButtons() {
//    // Firebase RealtimeDB’de "komut" yoluna referans
//    val komutRef = FirebaseDatabase.getInstance().getReference("komut")
//
//    Column(
//        modifier = Modifier
//            .fillMaxWidth()
//            .padding(16.dp),
//        verticalArrangement = Arrangement.spacedBy(12.dp)
//    ) {
//        Button(
//            onClick = { komutRef.setValue("kapi_ac") }, colors = ButtonDefaults.buttonColors(
//                containerColor = MaterialTheme.colorScheme.secondary,
//                contentColor = MaterialTheme.colorScheme.onSecondary
//            )
//        ) {
//            Text("Kapı Aç")
//        }
//        Button(
//            onClick = { komutRef.setValue("kamera_foto") }, colors = ButtonDefaults.buttonColors(
//                containerColor = MaterialTheme.colorScheme.secondary,
//                contentColor = MaterialTheme.colorScheme.onSecondary
//            )
//        ) {
//            Text("Fotoğraf Çek")
//        }
//        Button(
//            onClick = { komutRef.setValue("vana_ac") }, colors = ButtonDefaults.buttonColors(
//                containerColor = MaterialTheme.colorScheme.secondary,
//                contentColor = MaterialTheme.colorScheme.onSecondary
//            )
//        ) {
//            Text("Gaz Vanasını Aç")
//        }
//        Button(
//            onClick = { komutRef.setValue("vana_kapat") }, colors = ButtonDefaults.buttonColors(
//                containerColor = MaterialTheme.colorScheme.secondary,
//                contentColor = MaterialTheme.colorScheme.onSecondary
//            )
//        ) {
//            Text("Gaz Vanasını Kapat")
//        }
//        Button(
//            onClick = { komutRef.setValue("buzzer_kapat") },
//            colors = ButtonDefaults.buttonColors(
//                containerColor = MaterialTheme.colorScheme.secondary,
//                contentColor = MaterialTheme.colorScheme.onSecondary
//            )
//        ) {
//            Text("Buzzer'ı Kapat")
//        }
//    }
//}

@Composable
fun JoinWithInviteCodeScreen(navController: NavHostController) {
    val context = LocalContext.current
    val firestore = Firebase.firestore
    val userId = FirebaseAuth.getInstance().currentUser?.uid ?: return

    var inputCode by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var showConfirmDialog by remember { mutableStateOf(false) }
    var pendingFamilyId by remember { mutableStateOf<String?>(null) }
    var pendingInviteId by remember { mutableStateOf<String?>(null) }
    var oldFamilyId by remember { mutableStateOf<String?>(null) }
    var oldFamilyName by remember { mutableStateOf<String?>(null) }
    var inFamily by remember { mutableStateOf(false) }
    val currentUser = FirebaseAuth.getInstance().currentUser


    // Mevcut aile ID'sini al
    LaunchedEffect(userId) {
        firestore.collection("UsersTest").document(userId)
            .get()
            .addOnSuccessListener { doc -> oldFamilyId = doc.getString("familyId")
                inFamily = doc.getBoolean("inFamily") == true}
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.Center
    ) {
        OutlinedTextField(
            value = inputCode,
            onValueChange = { inputCode = it },
            label = { Text("Invitation Code") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(16.dp))

        Button(
            onClick = {
                val code = inputCode.trim()
                if (code.isEmpty()) {
                    Toast.makeText(context, "Please enter a code", Toast.LENGTH_SHORT).show()
                    return@Button
                }
                isLoading = true
                firestore.collection("invites")
                    .whereEqualTo("code", code)
                    .whereEqualTo("isUsed", false)
                    .limit(1)
                    .get()
                    .addOnSuccessListener { result ->
                        if (result.isEmpty) {
                            Toast.makeText(context, "Code is invalid or already used", Toast.LENGTH_SHORT).show()
                            isLoading = false
                            return@addOnSuccessListener
                        }

                        val inviteDoc = result.documents[0]
                        val newFamilyId = inviteDoc.getString("familyId")
                        if (newFamilyId == null) {
                            Toast.makeText(context, "Code is invalid", Toast.LENGTH_SHORT).show()
                            isLoading = false
                            return@addOnSuccessListener
                        }
                        val inviteId = inviteDoc.id

                        firestore.collection("UsersTest").document(userId)
                            .get()
                            .addOnSuccessListener { userDoc ->
                                val userEmail = userDoc.getString("E-Mail") ?: ""
                                val userName = userDoc.getString("User Name") ?: ""
                                val currentFamily = userDoc.getString("familyId")
                                // Use the fresh value, not the one loaded when the screen opened
                                inFamily = userDoc.getBoolean("inFamily") == true

                                if (inFamily && currentFamily == newFamilyId) {
                                    // Already a member: re-joining would overwrite the role (e.g. Admin -> Member)
                                    Toast.makeText(context, "You are already in this family", Toast.LENGTH_SHORT).show()
                                    isLoading = false
                                } else if (currentFamily != null && inFamily) {
                                    // Kullanıcı zaten başka bir ailede, onay al
                                    oldFamilyId = currentFamily
                                    pendingFamilyId = newFamilyId
                                    pendingInviteId = inviteId
                                    oldFamilyName = currentFamily // (Opsiyonel: familyName almak istersen çekebilirsin)
                                    showConfirmDialog = true
                                    isLoading = false
                                } else {
                                    // İlk kez katılıyor ya da aynı aileye
                                    joinFamily(userId, newFamilyId, inviteId, userName, userEmail, context) {
                                        isLoading = false
                                    }
                                }
                            }
                            .addOnFailureListener {
                                Toast.makeText(context, "Something went wrong", Toast.LENGTH_SHORT).show()
                                isLoading = false
                            }
                    }
                    .addOnFailureListener {
                        Toast.makeText(context, "Something went wrong", Toast.LENGTH_SHORT).show()
                        isLoading = false
                    }
            },
            enabled = !isLoading,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary
            )
        ) {
            if (isLoading) CircularProgressIndicator(Modifier.size(20.dp).padding(end = 8.dp))
            Text("Join")
        }

// 🔽 AlertDialog mantıklı hale getirildi:
        if (showConfirmDialog && pendingFamilyId != null && pendingInviteId != null && inFamily) {
            AlertDialog(
                onDismissRequest = { showConfirmDialog = false },
                title = { Text("Family Change") },
                text = { Text("You are already in a family. Do you want to leave and join the new family?") },
                confirmButton = {
                    TextButton(onClick = {
                        showConfirmDialog = false
                        isLoading = true
                        firestore.collection("UsersTest").document(userId)
                            .get()
                            .addOnSuccessListener { doc ->
                                val name = doc.getString("User Name").orEmpty()
                                val email = doc.getString("E-Mail").orEmpty()
                                joinFamily(
                                    userId, pendingFamilyId!!, pendingInviteId!!, name, email, context,
                                    oldFamilyId = oldFamilyId
                                ) {
                                    isLoading = false
                                }
                            }
                            .addOnFailureListener {
                                Toast.makeText(context, "Something went wrong", Toast.LENGTH_SHORT).show()
                                isLoading = false
                            }
                    }) { Text("Yes, continue") }
                },
                dismissButton = {
                    TextButton(onClick = { showConfirmDialog = false }) { Text("Cancel") }
                }
            )
        }
    }
}

/**
 * Calls [onReady] with a function that adds the writes taking [userId] out of [familyId]
 * to a batch. When the user is the owner and the last member, the family is deleted too.
 * Must run while the user is still a member, because only members can read the member list.
 */
private fun prepareLeaveWrites(
    userId: String,
    familyId: String,
    onReady: (addWrites: (WriteBatch) -> Unit) -> Unit
) {
    val firestore = Firebase.firestore
    val familyRef = firestore.collection("Families").document(familyId)
    val familyTask = familyRef.get()
    val membersTask = familyRef.collection("members").get()

    Tasks.whenAllComplete(familyTask, membersTask).addOnCompleteListener {
        val isOwner = familyTask.isSuccessful && familyTask.result.getString("ownerId") == userId
        val isLastMember = membersTask.isSuccessful &&
                membersTask.result.documents.all { it.id == userId }

        onReady { batch ->
            batch.delete(familyRef.collection("members").document(userId))
            if (isOwner && isLastMember) {
                batch.delete(familyRef)
                batch.delete(firestore.collection("Rooms").document(familyId))
            }
        }
    }
}

private fun joinFamily(
    userId: String,
    familyId: String,
    inviteDocId: String,
    name: String,
    email: String,
    context: Context,
    oldFamilyId: String? = null,
    onComplete: () -> Unit
) {
    val firestore = Firebase.firestore

    val memberInfo = mapOf(
        "userId" to userId,
        "name" to name,
        "email" to email,
        "joinedAt" to Date(),
        "role" to "Member",
        // The security rules check that this invitation is used in the same batch
        "inviteId" to inviteDocId
    )

    // All writes succeed or fail together, and the security rules can check them as a whole
    val batch = firestore.batch()
    batch.update(
        firestore.collection("UsersTest").document(userId),
        "familyId", familyId, "inFamily", true
    )
    batch.set(
        firestore.collection("Families").document(familyId)
            .collection("members").document(userId),
        memberInfo
    )
    batch.update(firestore.collection("invites").document(inviteDocId), "isUsed", true)

    fun commit() {
        batch.commit()
            .addOnSuccessListener {
                Toast.makeText(context, "Joined successfully!", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener {
                Toast.makeText(context, "Join failed: ${it.message}", Toast.LENGTH_SHORT).show()
            }
            .addOnCompleteListener { onComplete() }
    }

    if (oldFamilyId != null && oldFamilyId != familyId) {
        prepareLeaveWrites(userId, oldFamilyId) { addLeaveWrites ->
            addLeaveWrites(batch)
            commit()
        }
    } else {
        commit()
    }
}


@Composable
fun FamilyMemberListScreen(navController: NavHostController) {
    val context = LocalContext.current
    val firestore = Firebase.firestore
    val auth = FirebaseAuth.getInstance()
    val currentUser = auth.currentUser
    val randomFamilyId = firestore.collection("Families").document().id

    var familyId by remember { mutableStateOf("") }
    var familyName by remember { mutableStateOf("") }
    var newFamilyName by remember { mutableStateOf("") }
    var isOwner by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    var inFamily by remember { mutableStateOf(false) }

    val memberList = remember { mutableStateListOf<FamilyMember>() }

    // Watch the user's document to know which family they belong to
    DisposableEffect(currentUser?.uid) {
        val registration = currentUser?.uid?.let { userId ->
            firestore.collection("UsersTest").document(userId)
                .addSnapshotListener { userDoc, _ ->
                    userDoc?.let {
                        inFamily = it.getBoolean("inFamily") == true
                        familyId = it.getString("familyId").orEmpty()
                    }
                }
        }
        onDispose { registration?.remove() }
    }

    // Watch the current family; when familyId changes the old listeners are removed,
    // so members of a previous family never show up in the list
    DisposableEffect(familyId) {
        memberList.clear()
        familyName = ""
        isOwner = false
        if (familyId.isEmpty()) return@DisposableEffect onDispose { }

        val familyRef = firestore.collection("Families").document(familyId)
        val familyRegistration = familyRef.addSnapshotListener { famDoc, _ ->
            famDoc?.let { doc ->
                familyName = doc.getString("familyName").orEmpty()
                isOwner = doc.getString("ownerId") == currentUser?.uid
            }
        }
        val membersRegistration = familyRef.collection("members")
            .addSnapshotListener { snap, _ ->
                memberList.clear()
                snap?.documents?.forEach { d ->
                    memberList.add(
                        FamilyMember(
                            id = d.getString("userId").orEmpty(),
                            name = d.getString("name").orEmpty(),
                            email = d.getString("email").orEmpty(),
                            joinDate = d.getTimestamp("joinedAt")?.toDate()?.toString().orEmpty(),
                            role = d.getString("role").orEmpty()
                        )
                    )
                }
            }
        onDispose {
            familyRegistration.remove()
            membersRegistration.remove()
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Spacer(Modifier.height(16.dp))

        if (inFamily) {
            FamilyNameCard(
                familyName = familyName,
                isOwner = isOwner,
                onEditClick = { showEditDialog = true }
            )
        }

        if (showEditDialog && isOwner) {
            EditFamilyNameDialog(
                currentName = familyName,
                onConfirm = { updated ->
                    firestore.collection("Families").document(familyId)
                        .update("familyName", updated)
                        .addOnSuccessListener {
                            Toast.makeText(context, "Family name updated!", Toast.LENGTH_SHORT).show()
                        }
                    showEditDialog = false
                },
                onDismiss = { showEditDialog = false }
            )
        }

        Spacer(Modifier.height(24.dp))
        Text("Family Members (${memberList.size})", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(memberList, key = { it.id }) { member ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("  ${member.name} (${member.role})", fontWeight = FontWeight.Bold)
                            if (isOwner && !member.role.equals("admin", ignoreCase = true) && member.id != currentUser?.uid) {
                                IconButton(onClick = {
                                    val batch = firestore.batch()
                                    batch.delete(
                                        firestore.collection("Families").document(familyId)
                                            .collection("members").document(member.id)
                                    )
                                    batch.update(
                                        firestore.collection("UsersTest").document(member.id),
                                        "inFamily", false, "familyId", randomFamilyId
                                    )
                                    batch.commit()
                                        .addOnSuccessListener {
                                            memberList.remove(member)
                                            Toast.makeText(context, "${member.name} Deleted", Toast.LENGTH_SHORT).show()
                                        }
                                        .addOnFailureListener {
                                            Toast.makeText(context, "Could not remove ${member.name}", Toast.LENGTH_SHORT).show()
                                        }
                                }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete")
                                }
                            }
                        }
                        Text("  Join Time: ${member.joinDate}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }


        Spacer(modifier = Modifier.height(24.dp))

        // 👇 Leave Family Butonu
        if (inFamily) {
            var showDialog by remember { mutableStateOf(false) }

            Button(
                onClick = { showDialog = true },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Red,
                    contentColor = Color.White
                )
            ) {
                Icon(Icons.Default.ExitToApp, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Leave Family")
            }

            if (showDialog) {
                AlertDialog(
                    onDismissRequest = { showDialog = false },
                    title = { Text("Leave Family") },
                    text = { Text("Are you sure you want to leave your family? This action cannot be undone.") },
                    confirmButton = {
                        TextButton(onClick = {
                            showDialog = false
                            currentUser?.uid?.let { uid ->
                                leaveFamily(uid, context) {
                                    navController.navigate("main") {
                                        popUpTo("main") { inclusive = true }
                                    }
                                }
                            }
                        }) {
                            Text("Yes, Leave")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDialog = false }) {
                            Text("Cancel")
                        }
                    }
                )
            }
        }
        else{
            OutlinedTextField(
                value = newFamilyName,
                onValueChange = { newFamilyName = it },
                label = { Text("Enter Your Family Name") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 16.dp)
            )

            Button(
                onClick = {
                    val nameToCreate = newFamilyName.trim()
                    if (nameToCreate.isEmpty()) {
                        Toast.makeText(context, "Please enter a family name", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    val currentTime = Date()
                    val newFamilyId = firestore.collection("Families").document().id
                    val roomsMap = mapOf(
                        "0" to "Kitchen",
                        "1" to "Corridor",
                        "2" to "Entrance"
                    )

                    currentUser?.uid?.let { uid ->
                        firestore.collection("UsersTest").document(uid).get()
                            .addOnSuccessListener { doc ->
                                val name = doc.getString("User Name").orEmpty()
                                val email = doc.getString("E-Mail").orEmpty()

                                val batch = firestore.batch()
                                val familyRef = firestore.collection("Families").document(newFamilyId)
                                val roomsRef = firestore.collection("Rooms").document(newFamilyId)

                                batch.set(
                                    familyRef,
                                    mapOf(
                                        "createdAt" to currentTime,
                                        "familyName" to nameToCreate,
                                        "ownerId" to uid
                                    )
                                )
                                batch.set(
                                    familyRef.collection("members").document(uid),
                                    mapOf(
                                        "email" to email,
                                        "joinedAt" to currentTime,
                                        "name" to name,
                                        "role" to "Admin",
                                        "userId" to uid
                                    )
                                )
                                batch.set(roomsRef, roomsMap)

                                val roomDevicesMap = mapOf(
                                    "Kitchen" to listOf("Gas Sensor"),
                                    "Corridor" to listOf("Heat Sensor"),
                                    "Entrance" to listOf("Motion Sensor")
                                )
                                roomDevicesMap.forEach { (roomName, devices) ->
                                    devices.forEach { device ->
                                        batch.set(
                                            roomsRef.collection(roomName).document(),
                                            mapOf("Device" to device)
                                        )
                                    }
                                }

                                batch.update(
                                    firestore.collection("UsersTest").document(uid),
                                    mapOf(
                                        "familyId" to newFamilyId,
                                        "inFamily" to true
                                    )
                                )

                                batch.commit().addOnSuccessListener {
                                    Toast.makeText(context, "Family created successfully!", Toast.LENGTH_SHORT).show()
                                }.addOnFailureListener {
                                    Toast.makeText(context, "Could not create family: ${it.message}", Toast.LENGTH_SHORT).show()
                                }
                            }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF4CAF50),
                    contentColor = Color.Black
                )
            ) {
                Icon(Icons.Default.FamilyRestroom, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Create Family", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}


@Composable
fun FamilyNameCard(
    familyName: String,
    isOwner: Boolean,
    onEditClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
//        elevation = CardDefaults.cardElevation(6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Home, contentDescription = null, modifier = Modifier.size(32.dp))
            Spacer(Modifier.width(12.dp))
            Text(" $familyName", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.weight(1f))
            if (isOwner) {
                IconButton(onClick = onEditClick) {
                    Icon(Icons.Default.Edit, contentDescription = "Ev")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditFamilyNameDialog(
    currentName: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var tempName by rememberSaveable { mutableStateOf(currentName) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Your Family Name") },
        text = {
            Column {
                OutlinedTextField(
                    value = tempName,
                    onValueChange = {
                        tempName = it
                        errorMsg = if (it.isBlank()) "Name can not be empty" else null
                    },
                    label = { Text("New Family Name") },
                    singleLine = true,
                    isError = errorMsg != null,
                    modifier = Modifier.fillMaxWidth()
                )
                errorMsg?.let {
                    Text(
                        it,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { if (tempName.isNotBlank()) onConfirm(tempName) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

//@Composable
//fun LeaveFamilyButtonWithDialog(
//    context: Context,
//    navController: NavHostController
//) {
//    val firestore = Firebase.firestore
//    val userId = FirebaseAuth.getInstance().currentUser?.uid ?: return
//    var showDialog by remember { mutableStateOf(false) }
//    var inFamily by remember { mutableStateOf(false) }
//
//    // Kullanıcının inFamily bilgisi Firestore'dan alınır
//    LaunchedEffect(userId) {
//        firestore.collection("UsersTest").document(userId)
//            .addSnapshotListener { snapshot, _ ->
//                inFamily = snapshot?.getBoolean("inFamily") == true
//            }
//    }
//    if(inFamily){
//    Button(
//        onClick = { showDialog = true },
//        modifier = Modifier
//            .fillMaxWidth()
//            .padding(16.dp),
//        colors = ButtonDefaults.buttonColors(
//            containerColor = Color.Red,
//            contentColor = Color.White
//        )
//    ) {
//        Icon(Icons.Default.ExitToApp, contentDescription = null)
//        Spacer(Modifier.width(8.dp))
//        Text("Leave Family")
//    }
//
//    if (showDialog) {
//        AlertDialog(
//            onDismissRequest = { showDialog = false },
//            title = { Text("Leave Family") },
//            text = { Text("Are you sure you want to leave your family? This action cannot be undone.") },
//            confirmButton = {
//                TextButton(
//                    onClick = {
//                        showDialog = false
//                        leaveFamily(userId, context) {
//                            // 👇 Ana ekrana dön
//                            navController.navigate("main") {
//                                popUpTo("main") { inclusive = true }
//                            }
//                        }
//                    }
//                ) {
//                    Text("Yes, Leave")
//                }
//            },
//            dismissButton = {
//                TextButton(onClick = { showDialog = false }) {
//                    Text("Cancel")
//                }
//            }
//        )
//    }
//}}
fun leaveFamily(
    userId: String,
    context: Context,
    onComplete: () -> Unit = {}
) {
    val firestore = Firebase.firestore
    val newRandomFamilyId = firestore.collection("Families").document().id

    firestore.collection("UsersTest").document(userId)
        .get()
        .addOnSuccessListener { userDoc ->
            val familyId = userDoc.getString("familyId")
            if (familyId.isNullOrEmpty()) {
                Toast.makeText(context, "No family found", Toast.LENGTH_SHORT).show()
                onComplete()
                return@addOnSuccessListener
            }

            prepareLeaveWrites(userId, familyId) { addLeaveWrites ->
                val batch = firestore.batch()
                batch.update(
                    firestore.collection("UsersTest").document(userId),
                    mapOf("familyId" to newRandomFamilyId, "inFamily" to false)
                )
                addLeaveWrites(batch)
                batch.commit()
                    .addOnSuccessListener {
                        Toast.makeText(context, "You left the family", Toast.LENGTH_SHORT).show()
                    }
                    .addOnFailureListener {
                        Toast.makeText(context, "Couldn't leave the family: ${it.message}", Toast.LENGTH_SHORT).show()
                    }
                    .addOnCompleteListener { onComplete() }
            }
        }
        .addOnFailureListener {
            Toast.makeText(context, "Couldn't load user data: ${it.message}", Toast.LENGTH_SHORT).show()
            onComplete()
        }
}





@Preview(showBackground = true, showSystemUi = true)
@Composable
fun GaserPreview() {
    CapstoneTheme {
        Gaser(paddingValues = PaddingValues(), navController = rememberNavController())
    }
}

