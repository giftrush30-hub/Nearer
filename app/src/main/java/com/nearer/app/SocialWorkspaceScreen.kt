package com.nearer.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONObject

@Composable
internal fun SocialWorkspaceScreen(
    onlineMode: Boolean,
    onBack: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val token = remember(context) { NeaRerOnlineSessionStore(context).readToken() }
    val posts = remember { mutableStateListOf<JSONObject>() }
    val stories = remember { mutableStateListOf<JSONObject>() }
    var storyDraft by remember { mutableStateOf("") }
    val commentsByPost = remember { mutableStateMapOf<String, List<JSONObject>>() }
    val expandedComments = remember { mutableStateMapOf<String, Boolean>() }
    var composer by remember { mutableStateOf("") }
    var commentDraft by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var publishing by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }

    suspend fun refreshFeed() {
        if (token.isNullOrBlank()) return
        loading = true
        try {
            val response = GiftRushOnlineApi.getSocialFeed(token, page = 1, limit = 25)
            val rows = response.optJSONArray("posts")
            posts.clear()
            if (rows != null) for (index in 0 until rows.length()) {
                rows.optJSONObject(index)?.let { posts.add(JSONObject(it.toString())) }
            }
            notice = if (posts.isEmpty()) "No posts yet. Your community's updates will appear here." else ""
        } catch (error: Exception) {
            notice = error.message ?: "Could not load the online community feed."
        } finally {
            loading = false
        }
    }

    suspend fun refreshStories() {
        if (token.isNullOrBlank()) return
        try {
            val response = GiftRushOnlineApi.getStories(token)
            val rows = response.optJSONArray("stories")
            stories.clear()
            if (rows != null) for (index in 0 until rows.length()) {
                rows.optJSONObject(index)?.let { stories.add(JSONObject(it.toString())) }
            }
        } catch (error: Exception) {
            notice = error.message ?: "Could not load stories."
        }
    }

    LaunchedEffect(onlineMode, token) {
        if (onlineMode && !token.isNullOrBlank()) {
            refreshFeed()
            refreshStories()
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(modifier = Modifier.weight(1f)) {
                Text("NEARER COMMUNITY", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                Text("People, ideas and updates", color = NeaRerPalette.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = onBack) { Text("Back", color = NeaRerPalette.Gold) }
        }

        when {
            !onlineMode -> {
                SocialInfoCard(
                    title = "Switch to Online",
                    message = "The community feed uses your internet connection. Your nearby chats and offline sharing continue to work separately."
                )
            }
            token.isNullOrBlank() -> {
                SocialInfoCard(
                    title = "Connect your online account",
                    message = "Connect an account from Home → NeaRer Online Account to read and publish community updates. Your local NeaRer profile remains separate."
                )
            }
            else -> {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = NeaRerPalette.Panel,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, NeaRerPalette.Border)
                ) {
                    Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Share an update", color = NeaRerPalette.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        OutlinedTextField(
                            value = composer,
                            onValueChange = { composer = it.take(5000) },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("What's happening?") },
                            minLines = 3,
                            maxLines = 5
                        )
                        Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = NeaRerPalette.Panel,
                    shape = RoundedCornerShape(17.dp),
                    border = BorderStroke(1.dp, NeaRerPalette.Border)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("Stories", color = NeaRerPalette.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        OutlinedTextField(
                            value = storyDraft,
                            onValueChange = { storyDraft = it.take(1000) },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("Share a short text story") },
                            singleLine = true
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${storyDraft.length}/1000", color = NeaRerPalette.TextMuted, fontSize = 10.sp)
                            TextButton(
                                enabled = storyDraft.isNotBlank() && !publishing,
                                onClick = {
                                    scope.launch {
                                        publishing = true
                                        try {
                                            GiftRushOnlineApi.createTextStory(token, storyDraft)
                                            storyDraft = ""
                                            refreshStories()
                                            notice = "Your story is live."
                                        } catch (error: Exception) {
                                            notice = error.message ?: "Could not publish your story."
                                        } finally { publishing = false }
                                    }
                                }
                            ) { Text("Share story", color = NeaRerPalette.Gold) }
                        }
                        if (stories.isNotEmpty()) {
                            stories.take(8).forEach { story ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(story.optString("authorName", "Member"), color = NeaRerPalette.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                        Text(story.optString("content"), color = NeaRerPalette.TextMuted, fontSize = 11.sp, maxLines = 2)
                                    }
                                    TextButton(onClick = {
                                        val id = story.optString("id")
                                        if (id.isNotBlank()) scope.launch {
                                            try { GiftRushOnlineApi.viewStory(token, id) }
                                            catch (error: Exception) { notice = error.message ?: "Could not record story view." }
                                        }
                                    }) { Text("View", color = NeaRerPalette.Gold) }
                                }
                            }
                        } else {
                            Text("No stories yet. Share a short update to start.", color = NeaRerPalette.TextMuted, fontSize = 10.sp)
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${composer.length}/5000", color = NeaRerPalette.TextMuted, fontSize = 10.sp)
                            Button(
                                enabled = composer.isNotBlank() && !publishing,
                                onClick = {
                                    scope.launch {
                                        publishing = true
                                        notice = ""
                                        try {
                                            GiftRushOnlineApi.createSocialPost(token, composer)
                                            composer = ""
                                            refreshFeed()
                                            notice = "Your update has been published."
                                        } catch (error: Exception) {
                                            notice = error.message ?: "Your update could not be published."
                                        } finally { publishing = false }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight),
                                shape = RoundedCornerShape(12.dp)
                            ) { Text(if (publishing) "Publishing…" else "Publish") }
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Community feed", color = NeaRerPalette.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    TextButton(onClick = { scope.launch { refreshFeed() } }, enabled = !loading) {
                        Text(if (loading) "Refreshing…" else "Refresh", color = NeaRerPalette.Gold)
                    }
                }
                if (posts.isEmpty() && !loading) {
                    SocialInfoCard("A fresh start", notice.ifBlank { "The latest community updates will show here." })
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(posts, key = { it.optString("id") }) { post ->
                            val postId = post.optString("id")
                            val expanded = expandedComments[postId] == true
                            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = NeaRerPalette.Panel,
                                    shape = RoundedCornerShape(18.dp),
                                    border = BorderStroke(1.dp, NeaRerPalette.Border)
                                ) {
                                    Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            post.optString("authorName", "NeaRer member"),
                                            color = NeaRerPalette.TextPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                        Text(
                                            post.optString("createdAt").replace("T", " ").take(16),
                                            color = NeaRerPalette.TextMuted,
                                            fontSize = 10.sp
                                        )
                                        Text(post.optString("content"), color = NeaRerPalette.TextPrimary, fontSize = 13.sp, lineHeight = 19.sp)
                                        Text(
                                            "${post.optInt("likesCount")} likes  ·  ${post.optInt("lovesCount")} loves  ·  ${post.optInt("commentsCount")} comments",
                                            color = NeaRerPalette.TextMuted,
                                            fontSize = 10.sp
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                            TextButton(onClick = {
                                                scope.launch {
                                                    try {
                                                        GiftRushOnlineApi.reactToSocialPost(token, postId, "like")
                                                        refreshFeed()
                                                    } catch (error: Exception) { notice = error.message ?: "Could not like this post." }
                                                }
                                            }) { Text(if (post.optBoolean("likedByMe")) "Liked" else "Like", color = NeaRerPalette.Gold) }
                                            TextButton(onClick = {
                                                scope.launch {
                                                    try {
                                                        GiftRushOnlineApi.reactToSocialPost(token, postId, "love")
                                                        refreshFeed()
                                                    } catch (error: Exception) { notice = error.message ?: "Could not love this post." }
                                                }
                                            }) { Text(if (post.optBoolean("lovedByMe")) "Loved" else "Love", color = NeaRerPalette.Gold) }
                                            TextButton(onClick = {
                                                expandedComments[postId] = !expanded
                                                if (!expanded && !commentsByPost.containsKey(postId)) {
                                                    scope.launch {
                                                        try {
                                                            val response = GiftRushOnlineApi.getSocialPostComments(token, postId)
                                                            val rows = response.optJSONArray("comments")
                                                            commentsByPost[postId] = buildList {
                                                                if (rows != null) for (i in 0 until rows.length()) rows.optJSONObject(i)?.let { add(JSONObject(it.toString())) }
                                                            }
                                                        } catch (error: Exception) { notice = error.message ?: "Could not load comments." }
                                                    }
                                                }
                                            }) { Text(if (expanded) "Hide comments" else "Comments", color = NeaRerPalette.Gold) }
                                        }
                                    }
                                }
                                if (expanded) {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        color = NeaRerPalette.RaisedPanel,
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                            (commentsByPost[postId] ?: emptyList()).forEach { comment ->
                                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Text(comment.optString("userName", "Member"), color = NeaRerPalette.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                                    Text(comment.optString("message"), color = NeaRerPalette.TextMuted, fontSize = 11.sp)
                                                }
                                            }
                                            OutlinedTextField(
                                                value = commentDraft,
                                                onValueChange = { commentDraft = it.take(2000) },
                                                modifier = Modifier.fillMaxWidth(),
                                                placeholder = { Text("Write a comment") },
                                                singleLine = true
                                            )
                                            Button(
                                                enabled = commentDraft.isNotBlank(),
                                                onClick = {
                                                    scope.launch {
                                                        try {
                                                            GiftRushOnlineApi.addSocialPostComment(token, postId, commentDraft)
                                                            commentDraft = ""
                                                            val response = GiftRushOnlineApi.getSocialPostComments(token, postId)
                                                            val rows = response.optJSONArray("comments")
                                                            commentsByPost[postId] = buildList {
                                                                if (rows != null) for (i in 0 until rows.length()) rows.optJSONObject(i)?.let { add(JSONObject(it.toString())) }
                                                            }
                                                            refreshFeed()
                                                        } catch (error: Exception) { notice = error.message ?: "Could not send your comment." }
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)
                                            ) { Text("Send comment") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (notice.isNotBlank()) Text(notice, color = NeaRerPalette.TextMuted, fontSize = 10.sp)
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
    }
}

@Composable
private fun SocialInfoCard(title: String, message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = NeaRerPalette.Panel,
        shape = RoundedCornerShape(17.dp),
        border = BorderStroke(1.dp, NeaRerPalette.Border)
    ) {
        Column(modifier = Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, color = NeaRerPalette.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(message, color = NeaRerPalette.TextMuted, fontSize = 11.sp, lineHeight = 16.sp)
        }
    }
}
