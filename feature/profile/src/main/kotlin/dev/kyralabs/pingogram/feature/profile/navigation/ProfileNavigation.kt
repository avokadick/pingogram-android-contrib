package dev.kyralabs.pingogram.feature.profile.navigation

import androidx.compose.ui.Modifier
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import dev.kyralabs.pingogram.core.navigation.MiniAppRoute
import dev.kyralabs.pingogram.core.navigation.ProfileRoute
import dev.kyralabs.pingogram.core.ui.transition.AvatarTransformKey
import dev.kyralabs.pingogram.core.ui.transition.ProvideNavAnimatedVisibilityScope
import dev.kyralabs.pingogram.core.ui.transition.avatarTransformTarget
import dev.kyralabs.pingogram.feature.profile.ui.ProfileMusicSlot
import dev.kyralabs.pingogram.feature.profile.ui.ProfileStoriesSlot
import dev.kyralabs.pingogram.feature.profile.ui.ProfileRoute as ProfileScreenRoute

/**
 * Adds a user's profile, [ProfileRoute], to the graph (`REQUIREMENTS.md` FR-P2), pushed above the screen it is opened
 * from. [onBack] leaves it; [onOpenChat] opens a chat (the private chat, a secret chat just started, a group or
 * channel a mention in the bio named), [onOpenProfile] another user's profile (a mention), [onOpenMedia] a photo, video
 * or GIF of the shared media in the media viewer, and [onOpenMessage] a file, song or voice message in the chat at its
 * message. [onEditContact], where the app has a contact editor, is what "Add to contacts" and "Edit contact" open for
 * the user; without it, those rows are left out. [onExportChat], where the app has the export page, is what "Export
 * chat" opens for the private chat (Saved Messages on one's own profile); without it, that row is left out.
 * [onChatWallpaper], where the app has the chat wallpaper page, is what "Wallpaper for this chat" opens for it.
 * [stories], where given, is the Stories tab before the shared media's (not for bots), and [profileMusic] their profile
 * music below the header. [onChatDeleted] leaves it once the chat with a deleted account was deleted ([onBack] where
 * not given), as the conversation below it is gone too. [onOpenMiniApp] opens a bot's Mini App ("Open app"). It grows
 * out of the conversation's avatar that opened it, and shrinks back into it (`docs/DESIGN_SYSTEM.md` §5,
 * [avatarTransformTarget]).
 */
fun NavGraphBuilder.profileScreen(
    onBack: () -> Unit,
    onOpenChat: (chatId: Long) -> Unit,
    onOpenProfile: (userId: Long) -> Unit,
    onOpenMedia: (chatId: Long, messageId: Long) -> Unit,
    onOpenMessage: (chatId: Long, messageId: Long) -> Unit,
    onEditContact: ((userId: Long) -> Unit)? = null,
    onExportChat: ((chatId: Long) -> Unit)? = null,
    onChatWallpaper: ((chatId: Long) -> Unit)? = null,
    stories: ProfileStoriesSlot? = null,
    profileMusic: ProfileMusicSlot? = null,
    onChatDeleted: (() -> Unit)? = null,
    onOpenMiniApp: ((MiniAppRoute) -> Unit)? = null,
) {
    composable<ProfileRoute> { entry ->
        val userId = entry.toRoute<ProfileRoute>().userId
        // It grows out of the conversation's avatar, and shrinks back into it.
        ProvideNavAnimatedVisibilityScope(this) {
            ProfileScreenRoute(
                onBack = onBack,
                onOpenChat = onOpenChat,
                onOpenProfile = onOpenProfile,
                onOpenMedia = onOpenMedia,
                onOpenMessage = onOpenMessage,
                modifier = Modifier.avatarTransformTarget(AvatarTransformKey.profile(userId)),
                onEditContact = onEditContact,
                onExportChat = onExportChat,
                onChatWallpaper = onChatWallpaper,
                stories = stories,
                profileMusic = profileMusic,
                onChatDeleted = onChatDeleted,
                onOpenMiniApp = onOpenMiniApp,
            )
        }
    }
}
