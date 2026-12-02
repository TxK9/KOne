package io.nekohasekai.sfa.compose.util.icons

import io.nekohasekai.sfa.R
import androidx.compose.ui.graphics.vector.ImageVector
import io.nekohasekai.sfa.compose.util.ProfileIcon

/**
 * Complete Material Icons Library following Google's official taxonomy
 * Icons are organized into categories as defined by Material Design guidelines
 *
 * Categories based on https://fonts.google.com/icons taxonomy:
 * - Action: User actions and common UI operations
 * - Alert: Warnings, errors, and notifications
 * - AV (Audio/Video): Media controls and playback
 * - Communication: Messaging, calls, emails
 * - Content: Content creation and management
 * - Device: Device-specific icons and features
 * - Editor: Text and content editing
 * - File: File types and operations
 * - Hardware: Physical hardware and peripherals
 * - Image: Image editing and gallery
 * - Maps: Location and navigation
 * - Navigation: App navigation and menus
 * - Notification: Alerts and status updates
 * - Places: Locations and venues
 * - Social: Social media and sharing
 * - Toggle: Switches and toggles
 */
object MaterialIconsLibrary {
    /**
     * All icon categories following Google's Material Design taxonomy
     */
    val categories: List<IconCategory> =
        listOf(
            IconCategory("Action", R.string.kone_icons_action, ActionIcons.icons),
            IconCategory("Alert", R.string.kone_icons_alert, AlertIcons.icons),
            IconCategory("Audio & Video", R.string.kone_icons_audio_video, AVIcons.icons),
            IconCategory("Communication", R.string.kone_icons_communication, CommunicationIcons.icons),
            IconCategory("Content", R.string.kone_icons_content, ContentIcons.icons),
            IconCategory("Device", R.string.kone_icons_device, DeviceIcons.icons),
            IconCategory("Editor", R.string.kone_icons_editor, EditorIcons.icons),
            IconCategory("File", R.string.kone_icons_file, FileIcons.icons),
            IconCategory("Hardware", R.string.kone_icons_hardware, HardwareIcons.icons),
            IconCategory("Image", R.string.kone_icons_image, ImageIcons.icons),
            IconCategory("Maps", R.string.kone_icons_maps, MapsIcons.icons),
            IconCategory("Navigation", R.string.kone_icons_navigation, NavigationIcons.icons),
            IconCategory("Notification", R.string.kone_icons_notification, NotificationIcons.icons),
            IconCategory("Places", R.string.kone_icons_places, PlacesIcons.icons),
            IconCategory("Social", R.string.kone_icons_social, SocialIcons.icons),
            IconCategory("Toggle", R.string.kone_icons_toggle, ToggleIcons.icons),
        )

    /**
     * Get all icons from all categories
     */
    private val indexedIcons by lazy { categories.flatMap { it.icons }.distinctBy { it.id } }
    private val byId by lazy { indexedIcons.associateBy { it.id } }

    fun getAllIcons(): List<ProfileIcon> = indexedIcons

    /**
     * Get an icon by its ID
     */
    fun getIconById(id: String): ImageVector? = byId[id]?.icon

    fun getLabelById(id: String): String? = byId[id]?.label

    /**
     * Get the category name for a given icon ID
     */
    fun getCategoryForIcon(iconId: String): String? {
        categories.forEach { category ->
            if (category.icons.any { it.id == iconId }) {
                return category.name
            }
        }
        return null
    }

    private val separators = Regex("""[\s_-]+""")
    private val searchKeys by lazy {
        indexedIcons.associate { icon ->
            icon.id to (icon.id + " " + icon.id.replace("_", "") + " " + icon.label).lowercase(java.util.Locale.ROOT)
        }
    }

    fun searchIcons(query: String, displayNames: Map<String, String> = emptyMap()): List<ProfileIcon> {
        val words = java.text.Normalizer.normalize(query, java.text.Normalizer.Form.NFKC)
            .lowercase(java.util.Locale.ROOT).split(separators).filter { it.isNotEmpty() }
        if (words.isEmpty()) return indexedIcons
        return indexedIcons.filter { icon ->
            val original = searchKeys.getValue(icon.id)
            val translated = displayNames[icon.id].orEmpty()
            words.all { original.contains(it) || translated.contains(it, ignoreCase = true) }
        }
    }

    /**
     * Get icons by category name
     */
    fun getIconsByCategory(categoryName: String): List<ProfileIcon> = categories.find { it.name.equals(categoryName, ignoreCase = true) }?.icons
        ?: emptyList()

    /**
     * Get total number of icons in the library
     */
    fun getTotalIconCount(): Int = indexedIcons.size

    /**
     * Get category names
     */
    fun getCategoryNames(): List<String> = categories.map { it.name }
}
