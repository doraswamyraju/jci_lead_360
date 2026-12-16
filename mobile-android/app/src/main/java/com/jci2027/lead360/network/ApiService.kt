package com.jci2027.lead360.network

import com.google.gson.GsonBuilder
import com.google.gson.JsonDeserializationContext
import com.google.gson.JsonDeserializer
import com.google.gson.JsonElement
import com.jci2027.lead360.model.TemplatesResponse
import com.jci2027.lead360.vendor.model.*
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.*
import java.lang.reflect.Type
import java.util.UUID
import java.util.concurrent.TimeUnit

object ApiClient {
    const val BASE_URL = "https://lead.jcitirupatiinnovations.com"

    private val resilientContactDeserializer = object : JsonDeserializer<SaveContactRequest> {
        override fun deserialize(
            json: JsonElement?,
            typeOfT: Type?,
            context: JsonDeserializationContext?
        ): SaveContactRequest {
            val obj = json?.asJsonObject
            fun str(key: String, default: String = ""): String {
                val el = obj?.get(key)
                return if (el == null || el.isJsonNull) default else runCatching { el.asString }.getOrDefault(default)
            }
            fun optStr(key: String): String? {
                val el = obj?.get(key)
                return if (el == null || el.isJsonNull) null else runCatching { el.asString }.getOrNull()?.takeIf { it.isNotBlank() }
            }
            return SaveContactRequest(
                id = str("id", "c_${UUID.randomUUID().toString().take(8)}"),
                name = str("name", "Visitor"),
                company = str("company", ""),
                designation = str("designation", ""),
                phone = str("phone", ""),
                email = str("email", ""),
                website = str("website", ""),
                address = str("address", ""),
                eventTag = str("eventTag", "Reciprocal QR Exchange"),
                locationName = str("locationName", ""),
                city = str("city", ""),
                notes = str("notes", ""),
                followUpDate = str("followUpDate", ""),
                photoUrl = optStr("photoUrl")
            )
        }
    }

    private val gson by lazy {
        GsonBuilder()
            .registerTypeAdapter(SaveContactRequest::class.java, resilientContactDeserializer)
            .create()
    }

    private val okHttpClient by lazy {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        OkHttpClient.Builder()
            .addInterceptor(logging)
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    val service: ApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(ApiService::class.java)
    }

    fun resolveUrl(path: String?): String? {
        if (path.isNullOrBlank()) return null
        return if (path.startsWith("http://") || path.startsWith("https://")) path
        else "$BASE_URL${if (path.startsWith("/")) "" else "/"}$path"
    }
}

data class LoginRequest(
    val email: String,
    val password: String
)

data class LoginResponse(
    val success: Boolean = false,
    val message: String? = null,
    val token: String? = null,
    val user: UserDto? = null
)

data class UserDto(
    val id: String? = null,
    val name: String? = null,
    val email: String? = null,
    val role: String? = null,
    val chapterName: String? = null,
    val phone: String? = null,
    val photoUrl: String? = null,
    val zone: String? = null,
    val businessName: String? = null,
    val gstin: String? = null,
    val serviceAreas: String? = null,
    val logoUrl: String? = null,
    val bankDetails: BankDetails? = null
)

data class UsersListResponse(
    val success: Boolean = false,
    val users: List<UserDto> = emptyList()
)

data class SaveContactRequest(
    val id: String = "c_${UUID.randomUUID().toString().take(8)}",
    val name: String = "",
    val company: String = "",
    val designation: String = "",
    val phone: String = "",
    val email: String = "",
    val website: String = "",
    val address: String = "",
    val eventTag: String = "Reciprocal QR Exchange",
    val locationName: String = "",
    val city: String = "",
    val notes: String = "",
    val followUpDate: String = "",
    val photoUrl: String? = null
)

data class SaveContactResponse(
    val success: Boolean = false,
    val message: String? = null,
    val contact: SaveContactRequest? = null
)

data class GetContactsResponse(
    val success: Boolean = false,
    val contacts: List<SaveContactRequest>? = emptyList()
)

data class UploadImageResponse(
    val success: Boolean = false,
    val fileUrl: String? = null,
    val filename: String? = null
)

data class UpdateOfficerRequest(
    val userId: String? = null,
    val name: String? = null,
    val phone: String? = null,
    val email: String? = null,
    val photoUrl: String? = null,
    val role: String? = null
)

data class UpdateChapterRequest(
    val chapterName: String? = null,
    val zone: String? = null,
    val phone: String? = null,
    val email: String? = null,
    val logoUrl: String? = null
)

data class ChapterDetails(
    val id: String? = null,
    val name: String? = null,
    val zone: String? = null,
    val phone: String? = null,
    val email: String? = null,
    val logoUrl: String? = null
)

data class ChapterDetailsResponse(
    val success: Boolean = false,
    val chapter: ChapterDetails? = null
)

data class CalendarEventDto(
    val id: String = "",
    val title: String = "",
    val category: String? = null,
    val targetDate: String? = null,
    val mandatory: Boolean? = null,
    val description: String? = null,
    val templateId: String? = null
)

data class CalendarEventsResponse(
    val success: Boolean = false,
    val count: Int? = 0,
    val events: List<CalendarEventDto>? = emptyList()
)

data class LeaderDto(
    val id: String = "",
    val name: String = "",
    val role: String? = null,
    val chapter: String? = null,
    val zone: String? = null,
    val phone: String? = null,
    val email: String? = null,
    val website: String? = null,
    val photoUrl: String? = null
)

data class LeaderProfileResponse(
    val success: Boolean = false,
    val leader: LeaderDto? = null
)

data class GenericSuccessResponse(
    val success: Boolean = false,
    val message: String? = null
)

data class NotificationItem(
    val id: String = "",
    val title: String = "",
    val message: String = "",
    val type: String? = "order",
    val read: Boolean = false,
    val contactId: String? = null,
    val data: Map<String, Any?>? = null,
    val createdAt: String? = null,
    val timestamp: String? = null
)

data class NotificationsResponse(
    val success: Boolean = false,
    val notifications: List<NotificationItem> = emptyList()
)

interface ApiService {
    @POST("/api/auth/login")
    suspend fun login(
        @Body request: LoginRequest
    ): Response<LoginResponse>

    @GET("/api/templates")
    suspend fun getTemplates(
        @Header("Authorization") token: String
    ): Response<TemplatesResponse>

    @GET("/api/templates/calendar/events")
    suspend fun getCalendarEvents(
        @Header("Authorization") token: String
    ): Response<CalendarEventsResponse>

    @GET("/api/card/profile/{userId}")
    suspend fun getLeaderProfile(
        @Path("userId") userId: String
    ): Response<LeaderProfileResponse>

    @POST("/api/contacts")
    suspend fun saveContact(
        @Header("Authorization") token: String,
        @Body contact: SaveContactRequest
    ): Response<SaveContactResponse>

    @PUT("/api/contacts/{id}")
    suspend fun updateContact(
        @Header("Authorization") token: String,
        @Path("id") id: String,
        @Body contact: SaveContactRequest
    ): Response<SaveContactResponse>

    @DELETE("/api/contacts/{id}")
    suspend fun deleteContact(
        @Header("Authorization") token: String,
        @Path("id") id: String
    ): Response<GenericSuccessResponse>

    @GET("/api/contacts")
    suspend fun getContacts(
        @Header("Authorization") token: String
    ): Response<GetContactsResponse>

    @Multipart
    @POST("/api/upload")
    suspend fun uploadImage(
        @Header("Authorization") token: String,
        @Part image: MultipartBody.Part,
        @Query("type") type: String = "asset"
    ): Response<UploadImageResponse>

    @POST("/api/users/officer-details")
    suspend fun updateOfficerDetails(
        @Header("Authorization") token: String,
        @Body request: UpdateOfficerRequest
    ): Response<GenericSuccessResponse>

    @GET("/api/users/chapter-details")
    suspend fun fetchChapterDetails(
        @Header("Authorization") token: String
    ): Response<ChapterDetailsResponse>

    @POST("/api/users/chapter-details")
    suspend fun updateChapterDetails(
        @Header("Authorization") token: String,
        @Body request: UpdateChapterRequest
    ): Response<GenericSuccessResponse>

    // Vendor & Catalog APIs
    @GET("/api/vendor/catalog")
    suspend fun getCatalog(
        @Query("category") category: String? = null,
        @Query("search") search: String? = null
    ): Response<CatalogResponse>

    @POST("/api/vendor/catalog")
    suspend fun saveCatalogItem(
        @Header("Authorization") token: String,
        @Body item: CatalogItem
    ): Response<GenericSuccessResponse>

    @DELETE("/api/vendor/catalog/{id}")
    suspend fun deleteCatalogItem(
        @Header("Authorization") token: String,
        @Path("id") id: String
    ): Response<GenericSuccessResponse>

    @GET("/api/vendor/orders")
    suspend fun getVendorOrders(
        @Header("Authorization") token: String
    ): Response<OrdersResponse>

    @POST("/api/vendor/orders")
    suspend fun placeOrder(
        @Header("Authorization") token: String,
        @Body order: PlaceOrderRequest
    ): Response<GenericSuccessResponse>

    @PUT("/api/vendor/orders/{id}/status")
    suspend fun updateOrderStatus(
        @Header("Authorization") token: String,
        @Path("id") orderId: String,
        @Body statusBody: Map<String, String>
    ): Response<GenericSuccessResponse>

    @GET("/api/vendor/rfqs")
    suspend fun getVendorRfqs(
        @Header("Authorization") token: String
    ): Response<RfqsResponse>

    @PUT("/api/vendor/profile")
    suspend fun updateVendorProfile(
        @Header("Authorization") token: String,
        @Body profile: VendorProfile
    ): Response<GenericSuccessResponse>

    @GET("/api/vendor/notifications")
    suspend fun getNotifications(
        @Header("Authorization") token: String
    ): Response<NotificationsResponse>

    @POST("/api/vendor/notifications/read-all")
    suspend fun markAllNotificationsRead(
        @Header("Authorization") token: String
    ): Response<GenericSuccessResponse>

    @POST("/api/users/fcm-token")
    suspend fun updateFcmToken(
        @Header("Authorization") token: String,
        @Body body: Map<String, String>
    ): Response<GenericSuccessResponse>

    // Super Admin APIs
    @GET("/api/users")
    suspend fun getAllUsers(
        @Header("Authorization") token: String
    ): Response<UsersListResponse>

    // Chapter Members & Approvals APIs
    @GET("/api/members")
    suspend fun getMembers(
        @Header("Authorization") token: String
    ): Response<MembersResponse>

    @GET("/api/members/celebrations")
    suspend fun getCelebrations(
        @Header("Authorization") token: String
    ): Response<CelebrationsResponse>

    @POST("/api/members")
    suspend fun saveMember(
        @Header("Authorization") token: String,
        @Body member: MemberDto
    ): Response<GenericSuccessResponse>

    @PUT("/api/members/{id}")
    suspend fun updateMember(
        @Header("Authorization") token: String,
        @Path("id") id: String,
        @Body member: MemberDto
    ): Response<GenericSuccessResponse>

    @PUT("/api/members/{id}")
    suspend fun updateMemberLocation(
        @Header("Authorization") token: String,
        @Path("id") id: String,
        @Body locationPayload: Map<String, @JvmSuppressWildcards Any>
    ): Response<GenericSuccessResponse>

    @POST("/api/members/{id}/approve")
    suspend fun approveMember(
        @Header("Authorization") token: String,
        @Path("id") id: String
    ): Response<GenericSuccessResponse>

    @DELETE("/api/members/{id}")
    suspend fun deleteMember(
        @Header("Authorization") token: String,
        @Path("id") id: String
    ): Response<GenericSuccessResponse>
}

data class MemberDto(
    val id: String = "",
    val name: String = "",
    val phone: String = "",
    val email: String? = "",
    val role: String? = "Active Member",
    val membershipType: String? = "Active Member",
    val joinYear: String? = "2027",
    val bloodGroup: String? = null,
    val dob: String? = "",
    val anniversaryDate: String? = "",
    val chapterName: String? = "",
    val chapterId: String? = "",
    val zone: String? = "",
    val businessName: String? = "",
    val designation: String? = "",
    val businessCategory: String? = "",
    val businessPhone: String? = "",
    val businessAddress: String? = "",
    val city: String? = "",
    val website: String? = "",
    val services: String? = "",
    val status: String? = "Active",
    val photoUrl: String? = null,
    val lat: Double? = null,
    val lng: Double? = null,
    val spouseName: String? = "",
    val daysUntil: Int? = 0,
    val celebrationType: String? = "",
    val isLocationSharingEnabled: Boolean? = null,
    val lastLocationUpdated: String? = null
)

data class CelebrationsData(
    val todayCount: Int = 0,
    val todayBirthdays: List<MemberDto> = emptyList(),
    val todayAnniversaries: List<MemberDto> = emptyList(),
    val upcomingBirthdays: List<MemberDto> = emptyList(),
    val upcomingAnniversaries: List<MemberDto> = emptyList()
)

data class CelebrationsResponse(
    val success: Boolean = false,
    val data: CelebrationsData = CelebrationsData()
)

data class MembersResponse(
    val success: Boolean = false,
    val count: Int = 0,
    val members: List<MemberDto> = emptyList()
)
