package com.domainlens.app

import android.content.Context
import androidx.room.Room
import com.domainlens.app.data.abuse.AbuseFormRepository
import com.domainlens.app.data.EndpointTester
import com.domainlens.app.data.ai.AiAnalyst
import com.domainlens.app.data.dns.DnsResolver
import com.domainlens.app.data.health.HealthChecker
import com.domainlens.app.data.intel.IntelClient
import com.domainlens.app.data.cert.CrtShClient
import com.domainlens.app.data.intel.IntelVendorCatalog
import com.domainlens.app.data.otx.OtxClient
import com.domainlens.app.data.hosting.HostingRepository
import com.domainlens.app.data.ip.AsnLookup
import com.domainlens.app.data.local.AppDatabase
import com.domainlens.app.data.local.SettingsStore
import com.domainlens.app.data.report.ReportChannelCatalog
import com.domainlens.app.data.remote.RdapApi
import com.domainlens.app.data.remote.RdapClient
import com.domainlens.app.data.source.DataSourceRepository
import com.domainlens.app.data.repo.BatchQuerier
import com.domainlens.app.data.repo.DomainRepository
import com.domainlens.app.data.repo.NetworkMonitor
import com.domainlens.app.data.scan.BlocklistFeed
import com.domainlens.app.data.scan.ScanRepository
import com.domainlens.app.data.scan.ScanVendorCatalog
import com.domainlens.app.data.scan.SecurityScanner
import com.domainlens.app.data.whois.WhoisServerDirectory
import com.domainlens.app.data.whois.WhoisTcpClient
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * 手工依赖容器：不引入 DI 框架，保持可读性。
 * 全应用复用同一个 OkHttpClient（连接池）与 Room 实例。
 */
class AppContainer(context: Context) {

    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
        explicitNulls = false
    }

    val settingsStore = SettingsStore(context)

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .callTimeout(12, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .addInterceptor(
            HttpLoggingInterceptor().apply {
                level = if (BuildConfig.DEBUG) {
                    HttpLoggingInterceptor.Level.BASIC
                } else {
                    HttpLoggingInterceptor.Level.NONE
                }
            }
        )
        .build()

    // Retrofit 只做 RDAP；baseUrl 必须有值，实际请求地址由 @Url 动态给出（设置页可改入口）
    private val retrofit: Retrofit = Retrofit.Builder()
        .baseUrl("https://rdap.org/")
        .client(okHttpClient)
        .build()

    private val database: AppDatabase = Room.databaseBuilder(
        context,
        AppDatabase::class.java,
        "domainlens.db"
    ).fallbackToDestructiveMigration().build()

    // RDAP 查询地址由 DataSourceRepository + 用户选择的数据源解析，客户端只负责发请求
    val rdapClient = RdapClient(
        api = retrofit.create(RdapApi::class.java),
        json = json
    )

    val dataSourceRepository = DataSourceRepository(context, json)

    private val whoisDirectory = WhoisServerDirectory(context, json)

    private val whoisClient = WhoisTcpClient(
        directory = whoisDirectory,
        timeoutMs = 8_000
    )

    private val dnsResolver = DnsResolver(context)
    private val asnLookup = AsnLookup(okHttpClient, json)

    val hostingRepository = HostingRepository(context, json, okHttpClient)
    val abuseFormRepository = AbuseFormRepository(context, json, okHttpClient)
    /** 报告底部“全球举报入口”，只做跳转 */
    val reportChannelCatalog = ReportChannelCatalog(context, json)
    /** 设置页「测试连接」用，只发一次无状态 GET */
    val endpointTester = EndpointTester(okHttpClient)

    val repository = DomainRepository(
        rdapClient = rdapClient,
        dataSourceRepository = dataSourceRepository,
        whoisClient = whoisClient,
        dnsResolver = dnsResolver,
        asnLookup = asnLookup,
        hostingRepository = hostingRepository,
        abuseFormRepository = abuseFormRepository,
        cacheDao = database.cacheDao(),
        settingsStore = settingsStore,
        networkMonitor = NetworkMonitor(context),
        json = json
    )

    val batchQuerier = BatchQuerier(repository)

    // ---------- 安全扫描 ----------
    private val networkMonitor = NetworkMonitor(context)

    private val scanVendorCatalog = ScanVendorCatalog(context, json)
    private val intelVendorCatalog = IntelVendorCatalog(context, json)
    private val intelClient = IntelClient(okHttpClient, json)
    private val otxClient = OtxClient(okHttpClient, json)
    val crtShClient = CrtShClient(context, okHttpClient, json)

    // 订阅源单文件可达数 MB，单独给更长的调用超时，避免被常规 12s 超时截断
    private val feedClient: OkHttpClient = okHttpClient.newBuilder()
        .callTimeout(120, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .connectTimeout(15, TimeUnit.SECONDS)
        .build()

    private val scanRefreshScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val blocklistFeed = BlocklistFeed(
        client = feedClient,
        cacheDir = File(context.cacheDir, "blocklists"),
        networkMonitor = networkMonitor,
        refreshScope = scanRefreshScope
    )

    private val aiAnalyst = AiAnalyst(json, okHttpClient)

    private val securityScanner = SecurityScanner(
        client = okHttpClient,
        json = json,
        dnsResolver = dnsResolver,
        blocklistFeed = blocklistFeed,
        intelCatalog = intelVendorCatalog,
        intelClient = intelClient,
        otxClient = otxClient,
        aiAnalyst = aiAnalyst,
        vendorLoader = { scanVendorCatalog.vendors() }
    )

    val intelCatalog = IntelVendorCatalog(context, json)

    val healthChecker = HealthChecker(
        client = okHttpClient,
        dnsResolver = dnsResolver
    )

    val scanRepository = ScanRepository(
        scanner = securityScanner,
        cacheDao = database.scanCacheDao(),
        settingsStore = settingsStore,
        json = json
    )
}