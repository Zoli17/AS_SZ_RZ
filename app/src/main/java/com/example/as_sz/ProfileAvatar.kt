package com.example.as_sz

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

val profileAvatars = listOf(
    R.drawable.avatar_blue,
    R.drawable.avatar_green,
    R.drawable.avatar_orange
)

@Composable
fun ProfileAvatar(
    avatarId: Int,
    modifier: Modifier = Modifier,
    contentDescription: String? = null
) {
    Image(
        painter = painterResource(profileAvatars.getOrElse(avatarId) { profileAvatars.first() }),
        contentDescription = contentDescription,
        modifier = modifier.size(80.dp).clip(CircleShape)
    )
}
