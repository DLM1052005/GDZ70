package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.GroupRole
import com.example.data.model.RoleBadgeHelper
import com.example.data.model.UserRole
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.GoldCoin
import com.example.ui.theme.IndigoAura
import com.example.ui.theme.resolveAvatarAccentColor
import java.io.ByteArrayOutputStream
import kotlin.math.max

@Composable
fun UserAvatarView(
    avatarBase64: String,
    avatarAccent: String,
    role: UserRole = UserRole.STUDENT,
    isGroup: Boolean = false,
    size: Dp = 44.dp,
    borderWidth: Dp = 1.5.dp,
    contentDescription: String? = "Аватар",
    modifier: Modifier = Modifier
) {
    val accent = if (isGroup) IndigoAura else resolveAvatarAccentColor(avatarAccent)
    val decodedBitmap = rememberCachedBase64Bitmap(base64 = avatarBase64, maxDimPx = 240)

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.22f))
            .border(borderWidth, accent.copy(alpha = 0.72f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (decodedBitmap != null) {
            Image(
                bitmap = decodedBitmap,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = when {
                    isGroup -> Icons.Default.Group
                    role == UserRole.ADMIN -> Icons.Default.Shield
                    role == UserRole.MODERATOR -> Icons.Default.Star
                    else -> Icons.Default.Person
                },
                contentDescription = contentDescription,
                tint = accent,
                modifier = Modifier.size(size * 0.52f)
            )
        }
    }
}

@Composable
fun GroupRoleBadge(
    groupRole: GroupRole,
    modifier: Modifier = Modifier
) {
    val (label, color, tag) = when (groupRole) {
        GroupRole.CREATOR -> Triple("Создатель", GoldCoin, "group_role_badge_creator")
        GroupRole.ADMIN -> Triple("Админ группы", IndigoAura, "group_role_badge_admin")
        GroupRole.MODERATOR -> Triple("Модератор группы", Color(0xFF34D399), "group_role_badge_moderator")
        GroupRole.MEMBER -> return
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.18f))
            .border(0.8.dp, color.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 1.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = color,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.2.sp
        )
    }
}

@Composable
fun RolePrefixBadge(
    targetRole: UserRole,
    targetHidePrefix: Boolean,
    viewerIsAdmin: Boolean,
    modifier: Modifier = Modifier
) {
    val badge = RoleBadgeHelper.resolveBadge(
        targetRole = targetRole,
        targetHidePrefix = targetHidePrefix,
        viewerIsAdmin = viewerIsAdmin
    ) ?: return

    val bgColor = if (badge.isAdminRole) {
        Color(0xFFEF4444).copy(alpha = 0.22f)
    } else {
        Color(0xFF10B981).copy(alpha = 0.22f)
    }
    val borderColor = if (badge.isAdminRole) {
        Color(0xFFEF4444).copy(alpha = 0.72f)
    } else {
        Color(0xFF10B981).copy(alpha = 0.72f)
    }
    val textColor = if (badge.isAdminRole) {
        Color(0xFFFF6B6B)
    } else {
        Color(0xFF34D399)
    }
    val tag = if (badge.isAdminRole) "role_badge_admin" else "role_badge_moderator"

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(bgColor)
            .border(0.8.dp, borderColor, RoundedCornerShape(5.dp))
            .padding(horizontal = 5.dp, vertical = 1.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = badge.label,
            color = textColor,
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.4.sp
        )
        if (badge.isStealthHidden && viewerIsAdmin) {
            Icon(
                imageVector = Icons.Default.VisibilityOff,
                contentDescription = "Префикс скрыт от остальных",
                tint = textColor.copy(alpha = 0.85f),
                modifier = Modifier
                    .size(10.dp)
                    .testTag("role_badge_hidden_cue")
            )
        }
    }
}

fun compressAvatarUriToBase64(context: Context, uri: Uri, maxDim: Int = 240): String {
    val rawBmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val src = ImageDecoder.createSource(context.contentResolver, uri)
        ImageDecoder.decodeBitmap(src) { dec, _, _ ->
            dec.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            dec.isMutableRequired = true
        }
    } else {
        @Suppress("DEPRECATION")
        MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
    }
    val largest = max(rawBmp.width, rawBmp.height).coerceAtLeast(1)
    val scaled = if (largest > maxDim) {
        val ratio = maxDim.toFloat() / largest.toFloat()
        Bitmap.createScaledBitmap(
            rawBmp,
            (rawBmp.width * ratio).toInt().coerceAtLeast(1),
            (rawBmp.height * ratio).toInt().coerceAtLeast(1),
            true
        )
    } else {
        rawBmp
    }
    val baos = ByteArrayOutputStream()
    scaled.compress(Bitmap.CompressFormat.JPEG, 82, baos)
    return Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
}
