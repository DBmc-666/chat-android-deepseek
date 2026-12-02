package com.yg.dschat.memo

import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yg.dschat.Ds
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 备忘库：文件夹（可嵌套）+ 笔记。
 * 助手只能通过工具弃置条目，物理删除只有用户能做。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemoListScreen(store: NoteStore, onBack: () -> Unit) {
    val colors = Ds.colors
    val main = remember { Handler(Looper.getMainLooper()) }

    var notes by remember { mutableStateOf<List<Note>>(emptyList()) }
    var subFolders by remember { mutableStateOf<List<Pair<Folder, Int>>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var loaded by remember { mutableStateOf(false) }
    var currentFolder by remember { mutableStateOf<String?>(null) }
    var path by remember { mutableStateOf<List<Pair<String?, String>>>(listOf(null to "备忘")) }
    var editor by remember { mutableStateOf<String?>(null) }
    var newFolderDialog by remember { mutableStateOf(false) }

    fun reload() {
        Thread {
            val fs = runCatching {
                store.folders()
                    .filter { it.parentId == currentFolder }
                    .map { it to store.countIn(it.id) }
            }.getOrDefault(emptyList())
            val ns = runCatching {
                store.queryNotes(needle = query, folderId = currentFolder, limit = 200).map { it.note }
            }.getOrDefault(emptyList())
            val p = runCatching {
                if (currentFolder == null) {
                    listOf<Pair<String?, String>>(null to "备忘")
                } else {
                    val parts = store.folderPath(currentFolder!!).split('/').filter { it.isNotBlank() }
                    var acc: String? = null
                    val all = store.folders()
                    val built = ArrayList<Pair<String?, String>>()
                    built.add(null to "备忘")
                    for (name in parts) {
                        acc = all.firstOrNull {
                            it.name == name && it.parentId == acc
                        }?.id ?: acc
                        built.add(acc to name)
                    }
                    built
                }
            }.getOrDefault(listOf<Pair<String?, String>>(null to "备忘"))
            main.post {
                subFolders = fs
                notes = ns
                path = p
                loaded = true
            }
        }.start()
    }

    LaunchedEffect(currentFolder, query) { reload() }

    androidx.activity.compose.BackHandler {
        if (currentFolder != null) currentFolder = path.getOrNull(path.size - 2)?.first else onBack()
    }

    if (editor != null) {
        NoteEditScreen(
            store = store,
            noteId = editor!!.ifBlank { null },
            defaultFolder = currentFolder,
            onBack = {
                editor = null
                reload()
            },
            onChanged = { },
        )
        return
    }

    Scaffold(
        containerColor = colors.bg,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        "备忘录",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.labelPrimary,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = {
                        val parent = if (path.size >= 2) path[path.size - 2].first else null
                        if (currentFolder != null) currentFolder = parent else onBack()
                    }) {
                        Box(
                            Modifier.size(36.dp).clip(RoundedCornerShape(18.dp)).background(colors.layer3),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                "返回",
                                tint = colors.labelPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { newFolderDialog = true }) {
                        Icon(Icons.Default.CreateNewFolder, "新建文件夹", tint = colors.labelSecondary)
                    }
                    IconButton(onClick = { editor = "" }) {
                        Icon(Icons.Default.Add, "新建备忘", tint = colors.labelPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.bg),
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().padding(horizontal = 16.dp)) {
            // 面包屑
            if (path.size > 1) {
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        path.joinToString(" / ") { it.second },
                        fontSize = 12.sp,
                        color = colors.labelTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // 搜索框
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .clip(RoundedCornerShape(100.dp))
                    .background(colors.layer3)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.weight(1f),
                    textStyle = TextStyle(fontSize = 14.sp, color = colors.labelPrimary),
                    cursorBrush = SolidColor(colors.brand),
                    singleLine = true,
                    decorationBox = { inner ->
                        Box {
                            if (query.isEmpty()) {
                                Text("搜索备忘…", fontSize = 14.sp, color = colors.labelTertiary)
                            }
                            inner()
                        }
                    },
                )
            }

            Spacer(Modifier.height(12.dp))

            if (loaded && notes.isEmpty() && subFolders.isEmpty()) {
                Text(
                    if (query.isBlank()) "这里还没有内容。点右上角新建笔记或文件夹。"
                    else "没有匹配「$query」的备忘。",
                    modifier = Modifier.padding(top = 24.dp),
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                    color = colors.labelTertiary,
                )
            }

            LazyColumn(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 8.dp),
            ) {
                items(subFolders, key = { "f_" + it.first.id }) { (f, cnt) ->
                    FolderRow(name = f.name, count = cnt) { currentFolder = f.id }
                }
                items(notes, key = { "n_" + it.id }) { n ->
                    NoteRow(n) { editor = n.id }
                }
            }
        }
    }

    if (newFolderDialog) {
        NewFolderDialog(
            onDismiss = { newFolderDialog = false },
            onCreate = { name ->
                Thread {
                    runCatching {
                        if (currentFolder == null) {
                            store.ensureFolderPath(name)
                        } else {
                            store.ensureFolderPath(store.folderPath(currentFolder!!) + "/" + name)
                        }
                    }
                    main.post {
                        newFolderDialog = false
                        reload()
                    }
                }.start()
            },
        )
    }
}

@Composable
private fun FolderRow(name: String, count: Int, onClick: () -> Unit) {
    val colors = Ds.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.layer2)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Default.Folder,
            null,
            tint = colors.labelSecondary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            name,
            modifier = Modifier.weight(1f),
            fontSize = 15.sp,
            color = colors.labelPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text("$count 条", fontSize = 12.sp, color = colors.labelTertiary)
    }
}

@Composable
private fun NoteRow(note: Note, onClick: () -> Unit) {
    val colors = Ds.colors
    val fmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.layer2)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                note.title.ifBlank { "（无标题）" },
                modifier = Modifier.weight(1f),
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = colors.labelPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                fmt.format(Date(note.updatedAt)),
                fontSize = 11.sp,
                color = colors.labelTertiary,
            )
        }
        if (note.preview.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                note.preview,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = colors.labelSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun NewFolderDialog(onDismiss: () -> Unit, onCreate: (String) -> Unit) {
    val colors = Ds.colors
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新建文件夹") },
        text = {
            Column {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.layer3)
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (name.isEmpty()) {
                        Text("文件夹名", fontSize = 14.sp, color = colors.labelTertiary)
                    }
                    BasicTextField(
                        value = name,
                        onValueChange = { name = it },
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = TextStyle(fontSize = 14.sp, color = colors.labelPrimary),
                        cursorBrush = SolidColor(colors.brand),
                        singleLine = true,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "会建在当前文件夹下。也可以用「a/b」一次建出多层。",
                    fontSize = 11.sp,
                    color = colors.labelTertiary,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { if (name.isNotBlank()) onCreate(name.trim()) }) { Text("创建") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}
