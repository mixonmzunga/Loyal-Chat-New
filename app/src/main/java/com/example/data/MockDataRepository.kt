package com.example.data

import androidx.compose.ui.graphics.Color
import com.example.R
import com.example.model.AppNotification
import com.example.model.CallDirection
import com.example.model.CallRecord
import com.example.model.CallType
import com.example.model.ChatConversation
import com.example.model.ChatMessage
import com.example.model.CountryCode
import com.example.model.MediaItem
import com.example.model.NewsCategoryTab
import com.example.model.NewsPost
import com.example.model.NotificationType
import com.example.model.PollOption
import com.example.model.PostComment
import com.example.model.PostVisualType
import com.example.model.TrendingTopic
import com.example.model.UserProfile

/**
 * Isolated sample data source for the LoyalChat frontend UI prototype.
 * Designed to be swapped for repository/API implementations in a future backend phase.
 */
object MockDataRepository {

    val countries: List<CountryCode> = listOf(
        CountryCode("Malawi", "MW", "+265", "🇲🇼"),
        CountryCode("South Africa", "ZA", "+27", "🇿🇦"),
        CountryCode("Zambia", "ZM", "+260", "🇿🇲"),
        CountryCode("Tanzania", "TZ", "+255", "🇹🇿"),
        CountryCode("Kenya", "KE", "+254", "🇰🇪"),
        CountryCode("Nigeria", "NG", "+234", "🇳🇬"),
        CountryCode("United Kingdom", "GB", "+44", "🇬🇧"),
        CountryCode("United States", "US", "+1", "🇺🇸"),
        CountryCode("Canada", "CA", "+1", "🇨🇦"),
        CountryCode("India", "IN", "+91", "🇮🇳"),
        CountryCode("Germany", "DE", "+49", "🇩🇪"),
        CountryCode("Australia", "AU", "+61", "🇦🇺")
    )

    val currentUser = UserProfile(
        id = "user_mixon",
        fullName = "Mixon Mzunga",
        username = "@mixonmzunga",
        phone = "+265 999 123 456",
        location = "Malawi",
        bio = "Technology enthusiast | Community builder | Always learning.",
        isOnline = true,
        lastSeen = "Online",
        isVerified = true,
        isFollowing = false,
        isFollower = false,
        postsCount = 245,
        followersCount = "1.2K",
        followingCount = "560",
        avatarColorStart = Color(0xFF087BF0),
        avatarColorEnd = Color(0xFF38BDF8)
    )

    val users: List<UserProfile> = listOf(
        UserProfile(
            id = "user_alex",
            fullName = "Alex Thompson",
            username = "@alexthompson",
            phone = "+265 888 214 509",
            location = "Lilongwe, Malawi",
            bio = "Product designer & coffee lover. Crafting clean human experiences.",
            isOnline = true,
            lastSeen = "Online",
            isVerified = true,
            isFollowing = true,
            postsCount = 86,
            followersCount = "2.4K",
            followingCount = "412",
            avatarColorStart = Color(0xFF0284C7),
            avatarColorEnd = Color(0xFF38BDF8)
        ),
        UserProfile(
            id = "user_sarah",
            fullName = "Sarah Johnson",
            username = "@sarahjohnson",
            phone = "+265 991 458 772",
            location = "Blantyre, Malawi",
            bio = "Creative director & photographer. Turning everyday moments into stories.",
            isOnline = true,
            lastSeen = "Online",
            isVerified = true,
            isFollowing = true,
            postsCount = 134,
            followersCount = "4.8K",
            followingCount = "520",
            avatarColorStart = Color(0xFF087BF0),
            avatarColorEnd = Color(0xFF60A5FA),
            photoRes = R.drawable.img_social_portrait,
            isFemaleAvatar = true
        ),
        UserProfile(
            id = "user_jordan",
            fullName = "Jordan Lee",
            username = "@jordanlee",
            phone = "+27 82 554 9012",
            location = "Cape Town, South Africa",
            bio = "Full-stack engineer | Building open-source tools for Africa.",
            isOnline = true,
            lastSeen = "Online",
            isVerified = false,
            isFollowing = true,
            postsCount = 63,
            followersCount = "1.1K",
            followingCount = "298",
            avatarColorStart = Color(0xFF1D4ED8),
            avatarColorEnd = Color(0xFF38BDF8)
        ),
        UserProfile(
            id = "user_samantha",
            fullName = "Samantha Green",
            username = "@samanthagreen",
            phone = "+44 7700 900412",
            location = "London, UK",
            bio = "UI/UX researcher & nature explorer. Design with empathy.",
            isOnline = false,
            lastSeen = "Last seen 18m ago",
            isVerified = true,
            isFollowing = true,
            postsCount = 97,
            followersCount = "3.2K",
            followingCount = "445",
            avatarColorStart = Color(0xFF0EA5E9),
            avatarColorEnd = Color(0xFF7DD3FC),
            isFemaleAvatar = true
        ),
        UserProfile(
            id = "user_michael",
            fullName = "Michael Brown",
            username = "@michaelbrown",
            phone = "+254 712 345 678",
            location = "Nairobi, Kenya",
            bio = "Tech journalist & startup mentor. Exploring AI, cloud & mobile.",
            isOnline = true,
            lastSeen = "Online",
            isVerified = true,
            isFollowing = false,
            postsCount = 212,
            followersCount = "8.9K",
            followingCount = "610",
            avatarColorStart = Color(0xFF102A56),
            avatarColorEnd = Color(0xFF087BF0)
        ),
        UserProfile(
            id = "user_loyalchat",
            fullName = "LoyalChat Official",
            username = "@loyalchat",
            phone = "+265 800 555 000",
            location = "Global Community",
            bio = "Official LoyalChat announcements, tips, and community highlights.",
            isOnline = true,
            lastSeen = "Official Account",
            isVerified = true,
            isFollowing = true,
            postsCount = 418,
            followersCount = "142K",
            followingCount = "18",
            isBrand = true
        ),
        UserProfile(
            id = "user_emily",
            fullName = "Emily Davis",
            username = "@emilydavis",
            phone = "+1 415 555 0194",
            location = "San Francisco, USA",
            bio = "Community strategist & podcast host. Connect. Share. Grow.",
            isOnline = false,
            lastSeen = "Last seen 1h ago",
            isVerified = false,
            isFollowing = false,
            postsCount = 54,
            followersCount = "1.7K",
            followingCount = "390",
            avatarColorStart = Color(0xFF2563EB),
            avatarColorEnd = Color(0xFF38BDF8),
            isFemaleAvatar = true
        ),
        UserProfile(
            id = "user_david",
            fullName = "David Wilson",
            username = "@davidwilson",
            phone = "+260 977 321 890",
            location = "Lusaka, Zambia",
            bio = "Cloud architect & weekend cyclist.",
            isOnline = true,
            lastSeen = "Online",
            isVerified = false,
            isFollowing = false,
            postsCount = 39,
            followersCount = "780",
            followingCount = "240",
            avatarColorStart = Color(0xFF0369A1),
            avatarColorEnd = Color(0xFF00A8FF)
        ),
        UserProfile(
            id = "user_grace",
            fullName = "Grace Banda",
            username = "@gracebanda",
            phone = "+265 994 812 300",
            location = "Mzuzu, Malawi",
            bio = "Digital educator & youth mentor in northern Malawi.",
            isOnline = true,
            lastSeen = "Online",
            isVerified = true,
            isFollowing = true,
            postsCount = 115,
            followersCount = "3.6K",
            followingCount = "510",
            avatarColorStart = Color(0xFF087BF0),
            avatarColorEnd = Color(0xFF38BDF8),
            isFemaleAvatar = true
        ),
        UserProfile(
            id = "user_chisomo",
            fullName = "Chisomo Phiri",
            username = "@chisomophiri",
            phone = "+265 881 739 102",
            location = "Zomba, Malawi",
            bio = "Mobile developer & Lake Malawi explorer.",
            isOnline = false,
            lastSeen = "Last seen 2h ago",
            isVerified = false,
            isFollowing = true,
            postsCount = 72,
            followersCount = "940",
            followingCount = "315",
            avatarColorStart = Color(0xFF1E40AF),
            avatarColorEnd = Color(0xFF38BDF8)
        ),
        UserProfile(
            id = "user_nadia",
            fullName = "Nadia Okafor",
            username = "@nadiaokafor",
            phone = "+234 803 441 2901",
            location = "Lagos, Nigeria",
            bio = "Fintech product lead | Storytelling & community growth.",
            isOnline = true,
            lastSeen = "Online",
            isVerified = true,
            isFollowing = false,
            postsCount = 160,
            followersCount = "6.1K",
            followingCount = "480",
            avatarColorStart = Color(0xFF0284C7),
            avatarColorEnd = Color(0xFF7DD3FC),
            isFemaleAvatar = true
        ),
        UserProfile(
            id = "user_liam",
            fullName = "Liam Patel",
            username = "@liampatel",
            phone = "+91 98201 44512",
            location = "Bengaluru, India",
            bio = "Design systems engineer & typography geek.",
            isOnline = false,
            lastSeen = "Last seen 3h ago",
            isVerified = false,
            isFollowing = false,
            postsCount = 48,
            followersCount = "1.5K",
            followingCount = "210",
            avatarColorStart = Color(0xFF0F4C81),
            avatarColorEnd = Color(0xFF00A8FF)
        ),
        UserProfile(
            id = "user_daniel",
            fullName = "Daniel Kim",
            username = "@danielkim",
            phone = "+1 206 555 0147",
            location = "Seattle, USA",
            bio = "Realtime communications & audio engineer.",
            isOnline = true,
            lastSeen = "Online",
            isVerified = false,
            isFollowing = true,
            postsCount = 31,
            followersCount = "620",
            followingCount = "185",
            avatarColorStart = Color(0xFF087BF0),
            avatarColorEnd = Color(0xFF0EA5E9)
        ),
        UserProfile(
            id = "user_sophia",
            fullName = "Sophia Martinez",
            username = "@sophiamartinez",
            phone = "+1 305 555 0178",
            location = "Miami, USA",
            bio = "Travel filmmaker & remote work advocate.",
            isOnline = false,
            lastSeen = "Last seen yesterday",
            isVerified = true,
            isFollowing = false,
            postsCount = 188,
            followersCount = "11.2K",
            followingCount = "530",
            avatarColorStart = Color(0xFF2563EB),
            avatarColorEnd = Color(0xFF60A5FA),
            isFemaleAvatar = true
        ),
        UserProfile(
            id = "user_marcus",
            fullName = "Marcus Vance",
            username = "@marcusvance",
            phone = "+255 754 881 204",
            location = "Dar es Salaam, Tanzania",
            bio = "Tech World editor | Covering emerging digital ecosystems.",
            isOnline = true,
            lastSeen = "Online",
            isVerified = true,
            isFollowing = true,
            postsCount = 295,
            followersCount = "19.4K",
            followingCount = "140",
            avatarColorStart = Color(0xFF102A56),
            avatarColorEnd = Color(0xFF38BDF8)
        )
    )

    fun userById(id: String): UserProfile? =
        if (id == currentUser.id) currentUser else users.find { it.id == id }

    val conversations: List<ChatConversation> = listOf(
        ChatConversation(
            id = "conv_alex",
            title = "Alex Thompson",
            subtitle = "Online",
            lastMessage = "Hey! How are you doing today?",
            timestamp = "9:32 AM",
            unreadCount = 2,
            isGroup = false,
            isFavorite = true,
            isOnline = true,
            participantIds = listOf("user_mixon", "user_alex"),
            primaryUserId = "user_alex",
            avatarColorStart = Color(0xFF0284C7),
            avatarColorEnd = Color(0xFF38BDF8)
        ),
        ChatConversation(
            id = "conv_sarah",
            title = "Sarah Johnson",
            subtitle = "Online",
            lastMessage = "Great! Thanks for sharing.",
            timestamp = "8:45 AM",
            unreadCount = 1,
            isGroup = false,
            isFavorite = true,
            isOnline = true,
            participantIds = listOf("user_mixon", "user_sarah"),
            primaryUserId = "user_sarah",
            avatarColorStart = Color(0xFF087BF0),
            avatarColorEnd = Color(0xFF60A5FA)
        ),
        ChatConversation(
            id = "conv_jordan",
            title = "Jordan Lee",
            subtitle = "Online",
            lastMessage = "Looking forward to our project.",
            timestamp = "Yesterday",
            unreadCount = 0,
            isGroup = false,
            isFavorite = false,
            isOnline = true,
            participantIds = listOf("user_mixon", "user_jordan"),
            primaryUserId = "user_jordan",
            avatarColorStart = Color(0xFF1D4ED8),
            avatarColorEnd = Color(0xFF38BDF8)
        ),
        ChatConversation(
            id = "conv_samantha",
            title = "Samantha Green",
            subtitle = "Last seen 18m ago",
            lastMessage = "Let's discuss the design tomorrow.",
            timestamp = "Yesterday",
            unreadCount = 0,
            isGroup = false,
            isFavorite = true,
            isOnline = false,
            participantIds = listOf("user_mixon", "user_samantha"),
            primaryUserId = "user_samantha",
            avatarColorStart = Color(0xFF0EA5E9),
            avatarColorEnd = Color(0xFF7DD3FC)
        ),
        ChatConversation(
            id = "conv_michael",
            title = "Michael Brown",
            subtitle = "Online",
            lastMessage = "Are you attending the event?",
            timestamp = "Monday",
            unreadCount = 0,
            isGroup = false,
            isFavorite = false,
            isOnline = true,
            participantIds = listOf("user_mixon", "user_michael"),
            primaryUserId = "user_michael",
            avatarColorStart = Color(0xFF102A56),
            avatarColorEnd = Color(0xFF087BF0)
        ),
        ChatConversation(
            id = "conv_family",
            title = "Family Group",
            subtitle = "12 members • 4 online",
            lastMessage = "Blessings to everyone!",
            timestamp = "Monday",
            unreadCount = 3,
            isGroup = true,
            isFavorite = true,
            isOnline = true,
            participantIds = listOf("user_mixon", "user_grace", "user_chisomo", "user_sarah", "user_david"),
            groupDescription = "Family updates, weekend gatherings, and prayers across Malawi & beyond.",
            avatarColorStart = Color(0xFF087BF0),
            avatarColorEnd = Color(0xFF38BDF8)
        ),
        ChatConversation(
            id = "conv_programmers",
            title = "Programmers Community",
            subtitle = "48 members • 14 online",
            lastMessage = "New project discussion started.",
            timestamp = "Sunday",
            unreadCount = 5,
            isGroup = true,
            isFavorite = true,
            isOnline = true,
            participantIds = listOf("user_mixon", "user_jordan", "user_alex", "user_daniel", "user_liam", "user_chisomo"),
            groupDescription = "Kotlin, Jetpack Compose, cloud architecture, and open-source collaboration.",
            avatarColorStart = Color(0xFF102A56),
            avatarColorEnd = Color(0xFF00A8FF)
        ),
        ChatConversation(
            id = "conv_friends",
            title = "Friends Forever",
            subtitle = "9 members • 3 online",
            lastMessage = "Nice picture! Let's plan Lake Malawi soon.",
            timestamp = "Saturday",
            unreadCount = 0,
            isGroup = true,
            isFavorite = false,
            isOnline = true,
            participantIds = listOf("user_mixon", "user_alex", "user_sarah", "user_grace", "user_samantha"),
            groupDescription = "Weekend adventures, coffee meetups, and good memories.",
            avatarColorStart = Color(0xFF0EA5E9),
            avatarColorEnd = Color(0xFF38BDF8)
        ),
        ChatConversation(
            id = "conv_work",
            title = "Work Team",
            subtitle = "16 members • 7 online",
            lastMessage = "Okay, sounds good! Sprint review at 10am.",
            timestamp = "Friday",
            unreadCount = 0,
            isGroup = true,
            isFavorite = false,
            isOnline = true,
            participantIds = listOf("user_mixon", "user_samantha", "user_jordan", "user_emily", "user_daniel"),
            groupDescription = "Daily standups, design reviews, and product release milestones.",
            avatarColorStart = Color(0xFF1D4ED8),
            avatarColorEnd = Color(0xFF60A5FA)
        ),
        ChatConversation(
            id = "conv_grace",
            title = "Grace Banda",
            subtitle = "Online",
            lastMessage = "The community workshop slides are ready!",
            timestamp = "Thursday",
            unreadCount = 0,
            isGroup = false,
            isFavorite = false,
            isOnline = true,
            participantIds = listOf("user_mixon", "user_grace"),
            primaryUserId = "user_grace",
            avatarColorStart = Color(0xFF087BF0),
            avatarColorEnd = Color(0xFF38BDF8)
        ),
        ChatConversation(
            id = "conv_innovators",
            title = "Malawi Tech Innovators",
            subtitle = "84 members • 19 online",
            lastMessage = "Who is joining Friday's founder pitch?",
            timestamp = "Wednesday",
            unreadCount = 0,
            isGroup = true,
            isFavorite = false,
            isOnline = true,
            participantIds = listOf("user_mixon", "user_michael", "user_grace", "user_david", "user_marcus"),
            groupDescription = "Connecting founders, engineers, and community builders across Malawi.",
            avatarColorStart = Color(0xFF0369A1),
            avatarColorEnd = Color(0xFF38BDF8)
        )
    )

    val initialMessages: Map<String, List<ChatMessage>> = mapOf(
        "conv_alex" to listOf(
            ChatMessage(
                id = "m_alex_1",
                conversationId = "conv_alex",
                senderId = "user_alex",
                senderName = "Alex Thompson",
                text = "Hey! How are you?",
                timestamp = "9:15 AM",
                isFromMe = false,
                dateSeparator = "Today"
            ),
            ChatMessage(
                id = "m_alex_2",
                conversationId = "conv_alex",
                senderId = "user_mixon",
                senderName = "Mixon Mzunga",
                text = "Hi Alex! I'm good, thanks! How about you?",
                timestamp = "9:16 AM",
                isFromMe = true,
                isRead = true
            ),
            ChatMessage(
                id = "m_alex_3",
                conversationId = "conv_alex",
                senderId = "user_alex",
                senderName = "Alex Thompson",
                text = "Great! Just finished work. 😊",
                timestamp = "9:17 AM",
                isFromMe = false,
                reaction = "👏"
            ),
            ChatMessage(
                id = "m_alex_4",
                conversationId = "conv_alex",
                senderId = "user_mixon",
                senderName = "Mixon Mzunga",
                text = "Nice! Wanna grab coffee later?",
                timestamp = "9:20 AM",
                isFromMe = true,
                isRead = true,
                reaction = "❤️"
            ),
            ChatMessage(
                id = "m_alex_5",
                conversationId = "conv_alex",
                senderId = "user_alex",
                senderName = "Alex Thompson",
                text = "Sounds perfect! Where?",
                timestamp = "9:22 AM",
                isFromMe = false
            ),
            ChatMessage(
                id = "m_alex_6",
                conversationId = "conv_alex",
                senderId = "user_alex",
                senderName = "Alex Thompson",
                text = "Hey! How are you doing today?",
                timestamp = "9:32 AM",
                isFromMe = false
            )
        ),
        "conv_sarah" to listOf(
            ChatMessage(
                id = "m_sarah_1",
                conversationId = "conv_sarah",
                senderId = "user_sarah",
                senderName = "Sarah Johnson",
                text = "Morning Mixon! Did you see the sunrise photos from my latest project?",
                timestamp = "8:30 AM",
                isFromMe = false,
                dateSeparator = "Today"
            ),
            ChatMessage(
                id = "m_sarah_2",
                conversationId = "conv_sarah",
                senderId = "user_mixon",
                senderName = "Mixon Mzunga",
                text = "Yes! The workspace setup and lighting looked super clean.",
                timestamp = "8:36 AM",
                isFromMe = true,
                isRead = true,
                attachmentImageRes = R.drawable.img_news_workspace
            ),
            ChatMessage(
                id = "m_sarah_3",
                conversationId = "conv_sarah",
                senderId = "user_sarah",
                senderName = "Sarah Johnson",
                text = "Great! Thanks for sharing.",
                timestamp = "8:45 AM",
                isFromMe = false,
                reaction = "🙌"
            )
        ),
        "conv_jordan" to listOf(
            ChatMessage(
                id = "m_jordan_1",
                conversationId = "conv_jordan",
                senderId = "user_jordan",
                senderName = "Jordan Lee",
                text = "Pushed the updated architecture notes for the mobile client.",
                timestamp = "4:12 PM",
                isFromMe = false,
                dateSeparator = "Yesterday"
            ),
            ChatMessage(
                id = "m_jordan_2",
                conversationId = "conv_jordan",
                senderId = "user_mixon",
                senderName = "Mixon Mzunga",
                text = "Awesome, reviewing them right after our community call.",
                timestamp = "4:20 PM",
                isFromMe = true,
                isRead = true
            ),
            ChatMessage(
                id = "m_jordan_3",
                conversationId = "conv_jordan",
                senderId = "user_jordan",
                senderName = "Jordan Lee",
                text = "Looking forward to our project.",
                timestamp = "4:25 PM",
                isFromMe = false
            )
        ),
        "conv_samantha" to listOf(
            ChatMessage(
                id = "m_sam_1",
                conversationId = "conv_samantha",
                senderId = "user_samantha",
                senderName = "Samantha Green",
                text = "The sky-blue wave backgrounds feel really calming and crisp!",
                timestamp = "2:10 PM",
                isFromMe = false,
                dateSeparator = "Yesterday"
            ),
            ChatMessage(
                id = "m_sam_2",
                conversationId = "conv_samantha",
                senderId = "user_samantha",
                senderName = "Samantha Green",
                text = "Let's discuss the design tomorrow.",
                timestamp = "2:11 PM",
                isFromMe = false
            )
        ),
        "conv_michael" to listOf(
            ChatMessage(
                id = "m_mic_1",
                conversationId = "conv_michael",
                senderId = "user_michael",
                senderName = "Michael Brown",
                text = "Are you attending the event?",
                timestamp = "11:05 AM",
                isFromMe = false,
                dateSeparator = "Monday"
            ),
            ChatMessage(
                id = "m_mic_2",
                conversationId = "conv_michael",
                senderId = "user_mixon",
                senderName = "Mixon Mzunga",
                text = "Definitely! Looking forward to catching up in person.",
                timestamp = "11:18 AM",
                isFromMe = true,
                isRead = true
            )
        ),
        "conv_family" to listOf(
            ChatMessage(
                id = "m_fam_1",
                conversationId = "conv_family",
                senderId = "user_grace",
                senderName = "Grace Banda",
                text = "Happy Monday everyone! Wishing you all a peaceful week ahead.",
                timestamp = "8:00 AM",
                isFromMe = false,
                dateSeparator = "Monday"
            ),
            ChatMessage(
                id = "m_fam_2",
                conversationId = "conv_family",
                senderId = "user_mixon",
                senderName = "Mixon Mzunga",
                text = "Same to you Grace! Let's plan dinner this Sunday.",
                timestamp = "8:14 AM",
                isFromMe = true,
                isRead = true
            ),
            ChatMessage(
                id = "m_fam_3",
                conversationId = "conv_family",
                senderId = "user_chisomo",
                senderName = "Chisomo Phiri",
                text = "Blessings to everyone!",
                timestamp = "8:30 AM",
                isFromMe = false,
                reaction = "🙏"
            )
        ),
        "conv_programmers" to listOf(
            ChatMessage(
                id = "m_prog_1",
                conversationId = "conv_programmers",
                senderId = "user_jordan",
                senderName = "Jordan Lee",
                text = "Anyone experimenting with Material 3 adaptive layouts in Compose?",
                timestamp = "6:40 PM",
                isFromMe = false,
                dateSeparator = "Sunday"
            ),
            ChatMessage(
                id = "m_prog_2",
                conversationId = "conv_programmers",
                senderId = "user_alex",
                senderName = "Alex Thompson",
                text = "Yes! NavigationRail + list-detail panes feel super responsive on tablets.",
                timestamp = "6:44 PM",
                isFromMe = false
            ),
            ChatMessage(
                id = "m_prog_3",
                conversationId = "conv_programmers",
                senderId = "user_daniel",
                senderName = "Daniel Kim",
                text = "New project discussion started.",
                timestamp = "6:52 PM",
                isFromMe = false,
                reaction = "🚀"
            )
        ),
        "conv_friends" to listOf(
            ChatMessage(
                id = "m_fr_1",
                conversationId = "conv_friends",
                senderId = "user_sarah",
                senderName = "Sarah Johnson",
                text = "Captured this calm lake view earlier!",
                timestamp = "3:15 PM",
                isFromMe = false,
                dateSeparator = "Saturday",
                attachmentImageRes = R.drawable.img_news_landscape
            ),
            ChatMessage(
                id = "m_fr_2",
                conversationId = "conv_friends",
                senderId = "user_samantha",
                senderName = "Samantha Green",
                text = "Nice picture! Let's plan Lake Malawi soon.",
                timestamp = "3:22 PM",
                isFromMe = false
            )
        ),
        "conv_work" to listOf(
            ChatMessage(
                id = "m_wk_1",
                conversationId = "conv_work",
                senderId = "user_emily",
                senderName = "Emily Davis",
                text = "Okay, sounds good! Sprint review at 10am.",
                timestamp = "5:05 PM",
                isFromMe = false,
                dateSeparator = "Friday"
            )
        )
    )

    val callHistory: List<CallRecord> = listOf(
        CallRecord("call_1", "user_alex", "Alex Thompson", CallType.VOICE, CallDirection.INCOMING, "10:32 AM", "04:18"),
        CallRecord("call_2", "user_sarah", "Sarah Johnson", CallType.VOICE, CallDirection.OUTGOING, "9:15 AM", "12:04"),
        CallRecord("call_3", "user_michael", "Michael Brown", CallType.VOICE, CallDirection.MISSED, "Yesterday", null),
        CallRecord("call_4", "user_jordan", "Jordan Lee", CallType.VIDEO, CallDirection.OUTGOING, "Yesterday", "18:42"),
        CallRecord("call_5", "user_samantha", "Samantha Green", CallType.VOICE, CallDirection.INCOMING, "Monday", "07:55"),
        CallRecord("call_6", "user_grace", "Grace Banda", CallType.VIDEO, CallDirection.INCOMING, "Sunday", "24:10"),
        CallRecord("call_7", "user_david", "David Wilson", CallType.VOICE, CallDirection.MISSED, "Saturday", null),
        CallRecord("call_8", "user_nadia", "Nadia Okafor", CallType.VIDEO, CallDirection.OUTGOING, "Friday", "09:33"),
        CallRecord("call_9", "user_emily", "Emily Davis", CallType.VOICE, CallDirection.INCOMING, "Thursday", "03:20"),
        CallRecord("call_10", "user_chisomo", "Chisomo Phiri", CallType.VOICE, CallDirection.OUTGOING, "Wednesday", "06:45"),
        CallRecord("call_11", "user_daniel", "Daniel Kim", CallType.VIDEO, CallDirection.MISSED, "Tuesday", null)
    )

    val newsPosts: List<NewsPost> = listOf(
        NewsPost(
            id = "post_1",
            authorId = "user_alex",
            authorName = "Alex Thompson",
            authorUsername = "@alexthompson",
            isVerified = true,
            isFollowingAuthor = true,
            postedAt = "25m ago",
            content = "Good morning everyone! Wishing you all a productive and successful week. Keep pushing towards your dreams!",
            category = NewsCategoryTab.FOR_YOU,
            visualType = PostVisualType.DRAWABLE_IMAGE,
            imageRes = R.drawable.img_news_sunrise,
            likesCount = 184,
            commentsCount = 24,
            sharesCount = 14,
            isTrending = true,
            locationTag = "Lilongwe, Malawi"
        ),
        NewsPost(
            id = "post_2",
            authorId = "user_sarah",
            authorName = "Sarah Johnson",
            authorUsername = "@sarahjohnson",
            isVerified = true,
            isFollowingAuthor = true,
            postedAt = "1h ago",
            content = "Excited to announce that I have completed my latest project. It has been an amazing journey!",
            category = NewsCategoryTab.FOLLOWING,
            visualType = PostVisualType.DRAWABLE_IMAGE,
            imageRes = R.drawable.img_news_workspace,
            likesCount = 312,
            commentsCount = 41,
            sharesCount = 19,
            isLiked = true,
            isTrending = true,
            feelingTag = "Feeling Proud"
        ),
        NewsPost(
            id = "post_3",
            authorId = "user_loyalchat",
            authorName = "LoyalChat Official",
            authorUsername = "@loyalchat",
            isVerified = true,
            isFollowingAuthor = true,
            postedAt = "2h ago",
            content = "Welcome to LoyalChat! Connect with friends, share your stories and stay updated with your community.",
            category = NewsCategoryTab.TRENDING,
            visualType = PostVisualType.LOYALCHAT_PROMO,
            promoHeadline = "Connect. Share. Grow Together.",
            likesCount = 945,
            commentsCount = 128,
            sharesCount = 86,
            isSaved = true,
            isTrending = true
        ),
        NewsPost(
            id = "post_4",
            authorId = "user_michael",
            authorName = "Michael Brown",
            authorUsername = "@michaelbrown",
            isVerified = true,
            isFollowingAuthor = false,
            postedAt = "4h ago",
            content = "Technology continues to change the world. What new technology are you most excited about?",
            category = NewsCategoryTab.TRENDING,
            visualType = PostVisualType.POLL,
            imageRes = R.drawable.img_news_workspace,
            pollOptions = listOf(
                PollOption("opt_1", "On-Device Mobile AI", 420),
                PollOption("opt_2", "Spatial & AR Glasses", 215),
                PollOption("opt_3", "Clean Energy Grids", 340)
            ),
            likesCount = 267,
            commentsCount = 53,
            sharesCount = 21,
            isTrending = true
        ),
        NewsPost(
            id = "post_5",
            authorId = "user_samantha",
            authorName = "Samantha Green",
            authorUsername = "@samanthagreen",
            isVerified = true,
            isFollowingAuthor = true,
            postedAt = "5h ago",
            content = "Beautiful moments make life special. Never forget to appreciate the little things.",
            category = NewsCategoryTab.FOR_YOU,
            visualType = PostVisualType.DRAWABLE_IMAGE,
            imageRes = R.drawable.img_news_landscape,
            likesCount = 428,
            commentsCount = 37,
            sharesCount = 29,
            isSaved = true,
            locationTag = "Blue Alpine Lake"
        ),
        NewsPost(
            id = "post_6",
            authorId = "user_jordan",
            authorName = "Jordan Lee",
            authorUsername = "@jordanlee",
            isVerified = false,
            isFollowingAuthor = true,
            postedAt = "6h ago",
            content = "New week, new opportunities, new possibilities. Let's make it count!",
            category = NewsCategoryTab.LATEST,
            visualType = PostVisualType.INSPIRATIONAL_CARD,
            promoHeadline = "Small consistent steps build extraordinary momentum.",
            likesCount = 156,
            commentsCount = 18,
            sharesCount = 11
        ),
        NewsPost(
            id = "post_7",
            authorId = "user_grace",
            authorName = "Grace Banda",
            authorUsername = "@gracebanda",
            isVerified = true,
            isFollowingAuthor = true,
            postedAt = "7h ago",
            content = "Hosted 45 students today for our mobile coding & digital literacy workshop in Mzuzu. The future is bright!",
            category = NewsCategoryTab.FOLLOWING,
            visualType = PostVisualType.VIDEO_PREVIEW,
            imageRes = R.drawable.img_social_portrait,
            videoDuration = "01:45",
            likesCount = 520,
            commentsCount = 64,
            sharesCount = 44,
            isTrending = true,
            locationTag = "Mzuzu, Malawi"
        ),
        NewsPost(
            id = "post_8",
            authorId = "user_marcus",
            authorName = "Marcus Vance",
            authorUsername = "@marcusvance",
            isVerified = true,
            isFollowingAuthor = true,
            postedAt = "8h ago",
            content = "Tech World Digest: Community-driven social platforms are focusing on cleaner communication and meaningful connections.",
            category = NewsCategoryTab.TRENDING,
            visualType = PostVisualType.DRAWABLE_IMAGE,
            imageRes = R.drawable.img_news_sunrise,
            likesCount = 389,
            commentsCount = 49,
            sharesCount = 33,
            isTrending = true
        ),
        NewsPost(
            id = "post_9",
            authorId = "user_mixon",
            authorName = "Mixon Mzunga",
            authorUsername = "@mixonmzunga",
            isVerified = true,
            isFollowingAuthor = true,
            postedAt = "Yesterday",
            content = "Grateful to connect with builders across Lilongwe, Blantyre, and Mzuzu on LoyalChat. Let's keep growing together!",
            category = NewsCategoryTab.FOLLOWING,
            visualType = PostVisualType.LOYALCHAT_PROMO,
            promoHeadline = "Malawi Tech Community Hub",
            likesCount = 298,
            commentsCount = 45,
            sharesCount = 18,
            locationTag = "Malawi"
        ),
        NewsPost(
            id = "post_10",
            authorId = "user_nadia",
            authorName = "Nadia Okafor",
            authorUsername = "@nadiaokafor",
            isVerified = true,
            isFollowingAuthor = false,
            postedAt = "Yesterday",
            content = "Remote teams thrive when communication feels human, clear, and respectful of focus time.",
            category = NewsCategoryTab.FOR_YOU,
            visualType = PostVisualType.INSPIRATIONAL_CARD,
            promoHeadline = "Clarity + Empathy = Great Teams",
            likesCount = 214,
            commentsCount = 22,
            sharesCount = 15
        ),
        NewsPost(
            id = "post_11",
            authorId = "user_chisomo",
            authorName = "Chisomo Phiri",
            authorUsername = "@chisomophiri",
            isVerified = false,
            isFollowingAuthor = true,
            postedAt = "Yesterday",
            content = "Evening breeze by the water after shipping a major UI milestone. Nothing beats clear skies!",
            category = NewsCategoryTab.LATEST,
            visualType = PostVisualType.DRAWABLE_IMAGE,
            imageRes = R.drawable.img_news_landscape,
            likesCount = 132,
            commentsCount = 14,
            sharesCount = 6
        ),
        NewsPost(
            id = "post_12",
            authorId = "user_emily",
            authorName = "Emily Davis",
            authorUsername = "@emilydavis",
            isVerified = false,
            isFollowingAuthor = false,
            postedAt = "2 days ago",
            content = "Recording a new podcast episode on building healthy digital communities. Drop your questions below!",
            category = NewsCategoryTab.LATEST,
            visualType = PostVisualType.NONE,
            likesCount = 94,
            commentsCount = 27,
            sharesCount = 5
        ),
        NewsPost(
            id = "post_13",
            authorId = "user_daniel",
            authorName = "Daniel Kim",
            authorUsername = "@danielkim",
            isVerified = false,
            isFollowingAuthor = true,
            postedAt = "2 days ago",
            content = "Crystal-clear voice notes and low-latency video calls make distance disappear.",
            category = NewsCategoryTab.FOR_YOU,
            visualType = PostVisualType.DRAWABLE_IMAGE,
            imageRes = R.drawable.img_news_workspace,
            likesCount = 178,
            commentsCount = 19,
            sharesCount = 9
        ),
        NewsPost(
            id = "post_14",
            authorId = "user_david",
            authorName = "David Wilson",
            authorUsername = "@davidwilson",
            isVerified = false,
            isFollowingAuthor = false,
            postedAt = "3 days ago",
            content = "Morning coffee and system design diagrams before the city wakes up.",
            category = NewsCategoryTab.LATEST,
            visualType = PostVisualType.DRAWABLE_IMAGE,
            imageRes = R.drawable.img_news_sunrise,
            likesCount = 143,
            commentsCount = 11,
            sharesCount = 4
        ),
        NewsPost(
            id = "post_15",
            authorId = "user_sophia",
            authorName = "Sophia Martinez",
            authorUsername = "@sophiamartinez",
            isVerified = true,
            isFollowingAuthor = false,
            postedAt = "4 days ago",
            content = "Packing light for another documentary trip. Which city should I visit next?",
            category = NewsCategoryTab.TRENDING,
            visualType = PostVisualType.VIDEO_PREVIEW,
            imageRes = R.drawable.img_news_landscape,
            videoDuration = "00:58",
            likesCount = 610,
            commentsCount = 82,
            sharesCount = 31
        ),
        NewsPost(
            id = "post_16",
            authorId = "user_mixon",
            authorName = "Mixon Mzunga",
            authorUsername = "@mixonmzunga",
            isVerified = true,
            isFollowingAuthor = true,
            postedAt = "5 days ago",
            content = "Clean design systems make everyday communication effortless and joyful.",
            category = NewsCategoryTab.FOLLOWING,
            visualType = PostVisualType.DRAWABLE_IMAGE,
            imageRes = R.drawable.img_news_workspace,
            likesCount = 235,
            commentsCount = 29,
            sharesCount = 12
        )
    )

    val comments: List<PostComment> = listOf(
        PostComment("c_1", "post_1", "user_sarah", "Sarah Johnson", "Love this sunrise shot Alex! Have an amazing week.", "20m ago", 12, true),
        PostComment("c_2", "post_1", "user_mixon", "Mixon Mzunga", "Happy Monday Alex! Wishing you huge wins this week.", "15m ago", 8, false, replyToName = "Alex Thompson"),
        PostComment("c_3", "post_1", "user_jordan", "Jordan Lee", "Such great energy to start the morning.", "10m ago", 4),
        PostComment("c_4", "post_2", "user_alex", "Alex Thompson", "Congratulations Sarah! Your workspace looks inspiring.", "48m ago", 19, true),
        PostComment("c_5", "post_2", "user_samantha", "Samantha Green", "So proud of your hard work on this!", "40m ago", 11),
        PostComment("c_6", "post_2", "user_grace", "Grace Banda", "Can't wait to see the full showcase!", "32m ago", 7),
        PostComment("c_7", "post_3", "user_mixon", "Mixon Mzunga", "The new blue-gradient branding feels super clean and welcoming!", "1h ago", 42, true),
        PostComment("c_8", "post_3", "user_michael", "Michael Brown", "Excited to watch the LoyalChat community grow across Africa and beyond.", "1h ago", 28),
        PostComment("c_9", "post_3", "user_nadia", "Nadia Okafor", "Love the News + Chats integration in one place.", "52m ago", 16),
        PostComment("c_10", "post_4", "user_jordan", "Jordan Lee", "On-device AI + fast Compose UIs are game changers!", "3h ago", 15),
        PostComment("c_11", "post_4", "user_daniel", "Daniel Kim", "Real-time audio enhancement is underrated too.", "2h ago", 9),
        PostComment("c_12", "post_5", "user_emily", "Emily Davis", "What a peaceful reflection on the lake!", "4h ago", 14),
        PostComment("c_13", "post_5", "user_sarah", "Sarah Johnson", "Take me along next time Samantha!", "3h ago", 8, replyToName = "Samantha Green"),
        PostComment("c_14", "post_6", "user_chisomo", "Chisomo Phiri", "Needed this reminder today!", "5h ago", 6),
        PostComment("c_15", "post_7", "user_mixon", "Mixon Mzunga", "Inspiring work Grace! Mzuzu tech scene is thriving.", "6h ago", 23, true),
        PostComment("c_16", "post_7", "user_david", "David Wilson", "Would love to volunteer for the next cohort.", "5h ago", 11),
        PostComment("c_17", "post_8", "user_liam", "Liam Patel", "Thoughtful coverage as always Marcus.", "6h ago", 10),
        PostComment("c_18", "post_9", "user_grace", "Grace Banda", "Honored to build alongside you Mixon!", "Yesterday", 17),
        PostComment("c_19", "post_9", "user_alex", "Alex Thompson", "Lilongwe coffee meetup soon!", "Yesterday", 13),
        PostComment("c_20", "post_10", "user_samantha", "Samantha Green", "100% agreed — asynchronous clarity saves hours.", "Yesterday", 9),
        PostComment("c_21", "post_12", "user_nadia", "Nadia Okafor", "How do you onboard new moderators sustainably?", "1d ago", 7),
        PostComment("c_22", "post_15", "user_sophia", "Sophia Martinez", "Thinking Cape Town or Lilongwe next!", "3d ago", 18)
    )

    val notifications: List<AppNotification> = listOf(
        AppNotification("notif_1", "user_alex", "Alex Thompson", "liked your post.", "5m ago", NotificationType.LIKE, isRead = false, targetPostId = "post_9"),
        AppNotification("notif_2", "user_sarah", "Sarah Johnson", "commented on your photo: \"Love this community energy!\"", "18m ago", NotificationType.COMMENT, isRead = false, targetPostId = "post_16"),
        AppNotification("notif_3", "user_jordan", "Jordan Lee", "started following you.", "42m ago", NotificationType.FOLLOW, isRead = false),
        AppNotification("notif_4", "user_michael", "Michael Brown", "mentioned you in a post about mobile innovation.", "1h ago", NotificationType.MENTION, isRead = false, targetPostId = "post_4"),
        AppNotification("notif_5", "user_samantha", "Samantha Green", "sent you a message: \"Let's discuss the design tomorrow.\"", "2h ago", NotificationType.MESSAGE, isRead = true, targetConversationId = "conv_samantha"),
        AppNotification("notif_6", "user_loyalchat", "LoyalChat Official", "published a new update: Welcome to LoyalChat!", "3h ago", NotificationType.OFFICIAL, isRead = true, targetPostId = "post_3"),
        AppNotification("notif_7", "user_grace", "Grace Banda", "liked your comment on Mzuzu workshop.", "5h ago", NotificationType.LIKE, isRead = true, targetPostId = "post_7"),
        AppNotification("notif_8", "user_nadia", "Nadia Okafor", "started following you.", "Yesterday", NotificationType.FOLLOW, isRead = true),
        AppNotification("notif_9", "user_chisomo", "Chisomo Phiri", "replied in Family Group: \"Blessings to everyone!\"", "Monday", NotificationType.MESSAGE, isRead = true, targetConversationId = "conv_family"),
        AppNotification("notif_10", "user_marcus", "Marcus Vance", "featured your topic in Trending Discussions.", "Monday", NotificationType.MENTION, isRead = true, targetPostId = "post_8"),
        AppNotification("notif_11", "user_emily", "Emily Davis", "invited you to join Design Collective.", "Sunday", NotificationType.FOLLOW, isRead = true)
    )

    val trendingTopics: List<TrendingTopic> = listOf(
        TrendingTopic("t_1", "#LoyalChatLaunch", "Community", "14.2K posts", "Welcome stories, profile cards, and first connections across LoyalChat."),
        TrendingTopic("t_2", "#MalawiTech", "Innovation", "8.6K posts", "Founders, developers, and educators building software across Malawi."),
        TrendingTopic("t_3", "#DesignSystems", "UI & Craft", "6.4K posts", "Sky-blue palettes, responsive mobile layouts, and accessible typography."),
        TrendingTopic("t_4", "#MondayMotivation", "Lifestyle", "11.9K posts", "Morning sunrises, creative workspaces, and weekly goals."),
        TrendingTopic("t_5", "#OpenSourceAfrica", "Engineering", "4.8K posts", "Kotlin, Compose Multiplatform, and collaborative community tools.")
    )

    val sharedMedia: List<MediaItem> = listOf(
        MediaItem("med_1", "City Sunrise", "Alex Thompson", "Today", isVideo = false, imageRes = R.drawable.img_news_sunrise),
        MediaItem("med_2", "Creative Studio Desk", "Sarah Johnson", "Today", isVideo = false, imageRes = R.drawable.img_news_workspace),
        MediaItem("med_3", "Alpine Lake Reflection", "Samantha Green", "Yesterday", isVideo = false, imageRes = R.drawable.img_news_landscape),
        MediaItem("med_4", "Community Workshop Clip", "Grace Banda", "Yesterday", isVideo = true, duration = "01:45", imageRes = R.drawable.img_social_portrait),
        MediaItem("med_5", "Morning Horizon", "Mixon Mzunga", "Monday", isVideo = false, imageRes = R.drawable.img_news_sunrise),
        MediaItem("med_6", "Travel Highlight", "Sophia Martinez", "Sunday", isVideo = true, duration = "00:58", imageRes = R.drawable.img_news_landscape)
    )
}
