package com.example.data.network

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.example.data.model.CryptoOrder
import com.example.data.model.PremiumPricingCalculator
import com.example.data.model.TonAddressUtils
import com.example.data.model.TonConstants
import com.example.data.model.TonTransactionItem
import com.example.data.model.TonWalletOverview
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionSpec
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.TlsVersion
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class SupportedTonWalletOption(
    val id: String,
    val displayName: String,
    val packageName: String,
    val nativeScheme: String,
    val playStoreUrl: String,
    val description: String,
    val isInstalled: Boolean = false
)

object TonGramService {

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(ResilientDnsResolver)
            .retryOnConnectionFailure(true)
            .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(35, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    private val tls12Http1Spec = ConnectionSpec.Builder(ConnectionSpec.COMPATIBLE_TLS)
        .tlsVersions(TlsVersion.TLS_1_2)
        .build()

    private val fallbackHttp1Client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(ResilientDnsResolver)
            .retryOnConnectionFailure(true)
            .protocols(listOf(Protocol.HTTP_1_1))
            .connectionSpecs(listOf(tls12Http1Spec, ConnectionSpec.MODERN_TLS))
            .connectTimeout(22, TimeUnit.SECONDS)
            .readTimeout(35, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    private fun executeRequest(request: Request): Response {
        return try {
            httpClient.newCall(request).execute()
        } catch (err: IOException) {
            request.url.host.let { ResilientDnsResolver.rotateHostOrder(it) }
            fallbackHttp1Client.newCall(request).execute()
        }
    }

    private val knownGramWallets = listOf(
        SupportedTonWalletOption(
            id = "gramwallet",
            displayName = "Gram Wallet",
            packageName = "io.gramwallet.app",
            nativeScheme = "ton",
            playStoreUrl = "https://play.google.com/store/apps/details?id=io.gramwallet.app",
            description = "Официальный кошелёк для оплаты в GRAM (TON)"
        ),
        SupportedTonWalletOption(
            id = "tonkeeper",
            displayName = "Tonkeeper",
            packageName = "com.ton_keeper",
            nativeScheme = "tonkeeper",
            playStoreUrl = "https://play.google.com/store/apps/details?id=com.ton_keeper",
            description = "Популярный кошелёк TON (GRAM) — сразу заполняет адрес, сумму и Memo"
        )
    )

    /**
     * Builds a native TON (= GRAM, former Toncoin) transfer deep link WITHOUT ?jetton= so
     * wallets open a direct GRAM (TON) -> GRAM (TON) transfer instead of a third-party PoW jetton.
     */
    fun buildTonTransferUri(
        walletAddress: String = TonConstants.ADMIN_WALLET_ADDRESS,
        amountNano: Long,
        memoTag: String,
        scheme: String = "ton"
    ): String {
        val encWallet = Uri.encode(walletAddress.trim())
        val base = "$scheme://transfer/$encWallet?amount=${amountNano.coerceAtLeast(1L)}"
        val cleanMemo = memoTag.trim()
        return if (cleanMemo.isNotEmpty()) {
            "$base&text=${Uri.encode(cleanMemo)}"
        } else {
            base
        }
    }

    fun buildTonkeeperFallbackUrl(
        walletAddress: String = TonConstants.ADMIN_WALLET_ADDRESS,
        amountNano: Long,
        memoTag: String
    ): String {
        val encWallet = Uri.encode(walletAddress.trim())
        val base = "https://app.tonkeeper.com/transfer/$encWallet?amount=${amountNano.coerceAtLeast(1L)}"
        val cleanMemo = memoTag.trim()
        return if (cleanMemo.isNotEmpty()) {
            "$base&text=${Uri.encode(cleanMemo)}"
        } else {
            base
        }
    }

    private fun isPackageInstalled(pm: PackageManager, pkg: String): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(pkg, 0)
            }
            true
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Detects installed TON (GRAM) wallets plus any extra installed app handling `ton://`.
     */
    fun detectTonWallets(context: Context): List<SupportedTonWalletOption> {
        val pm = context.packageManager
        val knownDetected = knownGramWallets.map { w ->
            val byPkg = isPackageInstalled(pm, w.packageName)
            val byScheme = runCatching {
                val probe = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("${w.nativeScheme}://transfer/${TonConstants.ADMIN_WALLET_ADDRESS}")
                )
                val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.queryIntentActivities(probe, PackageManager.ResolveInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryIntentActivities(probe, 0)
                }
                resolved.any { info ->
                    val p = info.activityInfo?.packageName.orEmpty()
                    p == w.packageName || (w.nativeScheme != "ton" && p.isNotBlank())
                }
            }.getOrDefault(false)
            w.copy(isInstalled = byPkg || byScheme)
        }.toMutableList()

        runCatching {
            val probe = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("ton://transfer/${TonConstants.ADMIN_WALLET_ADDRESS}")
            )
            val handlers = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(probe, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(probe, 0)
            }
            val knownPackages = knownDetected.map { it.packageName }.toSet()
            for (ri in handlers) {
                val pkg = ri.activityInfo?.packageName.orEmpty()
                if (pkg.isBlank() || pkg in knownPackages || pkg == context.packageName) continue
                if (pkg.contains("chrome", true) || pkg.contains("browser", true)) continue
                val label = ri.loadLabel(pm).toString().ifBlank { pkg }
                knownDetected.add(
                    SupportedTonWalletOption(
                        id = pkg,
                        displayName = label,
                        packageName = pkg,
                        nativeScheme = "ton",
                        playStoreUrl = "https://play.google.com/store/apps/details?id=$pkg",
                        description = "Обнаруженный на устройстве TON-кошелёк",
                        isInstalled = true
                    )
                )
            }
        }
        return knownDetected
    }

    /**
     * Launches the selected (or best installed) TON wallet directly with recipient, native TON (GRAM),
     * exact nano amount and Memo.
     */
    fun launchTonWalletTransfer(
        context: Context,
        wallet: SupportedTonWalletOption?,
        walletAddress: String,
        amountNano: Long,
        memoTag: String
    ): Boolean {
        val candidateIntents = mutableListOf<Intent>()
        if (wallet != null) {
            val specificUri = buildTonTransferUri(
                walletAddress = walletAddress,
                amountNano = amountNano,
                memoTag = memoTag,
                scheme = wallet.nativeScheme
            )
            candidateIntents.add(
                Intent(Intent.ACTION_VIEW, Uri.parse(specificUri)).apply {
                    setPackage(wallet.packageName)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
            candidateIntents.add(
                Intent(Intent.ACTION_VIEW, Uri.parse(specificUri)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }
        val genericTonUri = buildTonTransferUri(
            walletAddress = walletAddress,
            amountNano = amountNano,
            memoTag = memoTag,
            scheme = "ton"
        )
        candidateIntents.add(
            Intent(Intent.ACTION_VIEW, Uri.parse(genericTonUri)).apply {
                if (wallet != null) setPackage(wallet.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
        candidateIntents.add(
            Intent(Intent.ACTION_VIEW, Uri.parse(genericTonUri)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
        val universalUrl = buildTonkeeperFallbackUrl(
            walletAddress = walletAddress,
            amountNano = amountNano,
            memoTag = memoTag
        )
        candidateIntents.add(
            Intent(Intent.ACTION_VIEW, Uri.parse(universalUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )

        for (intent in candidateIntents) {
            try {
                context.startActivity(intent)
                return true
            } catch (_: ActivityNotFoundException) {
            } catch (_: Throwable) {
            }
        }
        return false
    }

    fun openWalletStoreInstall(context: Context, wallet: SupportedTonWalletOption): Boolean {
        val marketIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("market://details?id=${wallet.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val webIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse(wallet.playStoreUrl)
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(marketIntent)
            true
        } catch (_: Throwable) {
            try {
                context.startActivity(webIntent)
                true
            } catch (_: Throwable) {
                false
            }
        }
    }

    /**
     * Fetches real-time native TON (GRAM) <-> RUB market exchange rate from public aggregators
     * (TonAPI v2 rates, CoinGecko `the-open-network`, and live USD->RUB FX fallback).
     */
    suspend fun fetchGramRubRateOrNull(): Double? = withContext(Dispatchers.IO) {
        var discoveredUsdPrice: Double? = null

        // 1. Primary: TonAPI live TON rate in RUB + USD
        try {
            val req = Request.Builder()
                .url("https://tonapi.io/v2/rates?tokens=ton&currencies=rub,usd")
                .header("Accept", "application/json")
                .build()
            executeRequest(req).use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    val rub = parseTonApiRatesJson(body)
                    if (rub != null && rub > 0.0) return@withContext rub
                    discoveredUsdPrice = parseTonApiUsdRateJson(body)
                }
            }
        } catch (_: Throwable) {
        }

        // 2. Secondary: CoinGecko live TON (the-open-network) price in RUB + USD
        try {
            val req = Request.Builder()
                .url("https://api.coingecko.com/api/v3/simple/price?ids=the-open-network&vs_currencies=rub,usd")
                .header("Accept", "application/json")
                .build()
            executeRequest(req).use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    val rub = parseCoinGeckoTonRubJson(body)
                    if (rub != null && rub > 0.0) return@withContext rub
                    if (discoveredUsdPrice == null) {
                        discoveredUsdPrice = parseCoinGeckoTonUsdJson(body)
                    }
                }
            }
        } catch (_: Throwable) {
        }

        // 3. Fallback: convert USD price to RUB via live FX endpoint
        val usdPrice = discoveredUsdPrice
        if (usdPrice != null && usdPrice > 0.0) {
            val rubPerUsd = fetchLiveUsdToRubRateOrNull()
            if (rubPerUsd != null && rubPerUsd > 0.0) {
                return@withContext usdPrice * rubPerUsd
            }
        }

        null
    }

    private fun fetchLiveUsdToRubRateOrNull(): Double? {
        return try {
            val req = Request.Builder()
                .url("https://open.er-api.com/v6/latest/USD")
                .header("Accept", "application/json")
                .build()
            executeRequest(req).use { resp ->
                if (!resp.isSuccessful) return null
                val obj = JSONObject(resp.body?.string().orEmpty())
                val rub = obj.optJSONObject("rates")?.optDouble("RUB", Double.NaN) ?: Double.NaN
                if (!rub.isNaN() && rub > 0.0) rub else null
            }
        } catch (_: Throwable) {
            null
        }
    }

    internal fun parseTonApiRatesJson(rawJson: String): Double? {
        return try {
            val obj = JSONObject(rawJson)
            val rates = obj.optJSONObject("rates") ?: return null
            val preferred = rates.optJSONObject("TON") ?: rates.optJSONObject("ton")
            if (preferred != null) {
                val prices = preferred.optJSONObject("prices")
                if (prices != null) {
                    val rub = prices.optDouble("RUB", Double.NaN)
                    if (!rub.isNaN() && rub > 0.0) return rub
                    val rubLower = prices.optDouble("rub", Double.NaN)
                    if (!rubLower.isNaN() && rubLower > 0.0) return rubLower
                }
            }
            val keys = rates.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val item = rates.optJSONObject(k) ?: continue
                val prices = item.optJSONObject("prices") ?: continue
                val rub = prices.optDouble("RUB", Double.NaN)
                if (!rub.isNaN() && rub > 0.0) return rub
                val rubLower = prices.optDouble("rub", Double.NaN)
                if (!rubLower.isNaN() && rubLower > 0.0) return rubLower
            }
            null
        } catch (_: Throwable) {
            null
        }
    }

    internal fun parseTonApiUsdRateJson(rawJson: String): Double? {
        return try {
            val obj = JSONObject(rawJson)
            val rates = obj.optJSONObject("rates") ?: return null
            val item = rates.optJSONObject("TON") ?: rates.optJSONObject("ton") ?: return null
            val prices = item.optJSONObject("prices") ?: return null
            val usd = prices.optDouble("USD", Double.NaN)
            if (!usd.isNaN() && usd > 0.0) usd else {
                val lower = prices.optDouble("usd", Double.NaN)
                if (!lower.isNaN() && lower > 0.0) lower else null
            }
        } catch (_: Throwable) {
            null
        }
    }

    internal fun parseCoinGeckoTonRubJson(rawJson: String): Double? {
        return try {
            val obj = JSONObject(rawJson)
            val ton = obj.optJSONObject("the-open-network") ?: return null
            val rub = ton.optDouble("rub", Double.NaN)
            if (!rub.isNaN() && rub > 0.0) rub else {
                val upper = ton.optDouble("RUB", Double.NaN)
                if (!upper.isNaN() && upper > 0.0) upper else null
            }
        } catch (_: Throwable) {
            null
        }
    }

    internal fun parseCoinGeckoTonUsdJson(rawJson: String): Double? {
        return try {
            val obj = JSONObject(rawJson)
            val ton = obj.optJSONObject("the-open-network") ?: return null
            val usd = ton.optDouble("usd", Double.NaN)
            if (!usd.isNaN() && usd > 0.0) usd else null
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Fetches wallet native TON (GRAM) balance and recent incoming transfers directly from TON public APIs.
     */
    suspend fun fetchWalletOverview(
        walletAddress: String = TonConstants.ADMIN_WALLET_ADDRESS,
        cachedRate: Double = TonConstants.DEFAULT_GRAM_RUB_RATE
    ): TonWalletOverview = withContext(Dispatchers.IO) {
        val errors = mutableListOf<String>()
        var tonBalance = 0.0

        try {
            val req = Request.Builder()
                .url("https://tonapi.io/v2/accounts/${Uri.encode(walletAddress)}")
                .header("Accept", "application/json")
                .build()
            executeRequest(req).use { resp ->
                if (resp.isSuccessful) {
                    val obj = JSONObject(resp.body?.string().orEmpty())
                    val nanoTon = obj.optLong("balance", 0L)
                    tonBalance = PremiumPricingCalculator.nanoToGram(nanoTon)
                } else {
                    errors.add("Account HTTP ${resp.code}")
                }
            }
        } catch (t: Throwable) {
            errors.add(t.localizedMessage ?: "Account error")
        }

        val liveRate = fetchGramRubRateOrNull() ?: cachedRate
        val txs = fetchIncomingGramTransactions(walletAddress)
        TonWalletOverview(
            walletAddress = walletAddress,
            tonBalance = tonBalance,
            gramBalance = tonBalance,
            gramRubRate = liveRate,
            recentTransactions = txs,
            statusError = if (txs.isEmpty() && errors.isNotEmpty()) errors.joinToString("; ") else null
        )
    }

    /**
     * Queries public TON indexers for incoming confirmed native TON (GRAM) transfers to `walletAddress`.
     */
    suspend fun fetchIncomingGramTransactions(
        walletAddress: String = TonConstants.ADMIN_WALLET_ADDRESS,
        limit: Int = 50
    ): List<TonTransactionItem> = withContext(Dispatchers.IO) {
        val collected = mutableListOf<TonTransactionItem>()

        // Source 1: TonAPI v2 events (TonTransfer actions with comment & status)
        try {
            val req = Request.Builder()
                .url("https://tonapi.io/v2/accounts/${Uri.encode(walletAddress)}/events?limit=$limit")
                .header("Accept", "application/json")
                .build()
            executeRequest(req).use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    collected.addAll(parseTonApiEventsJson(body, walletAddress))
                }
            }
        } catch (_: Throwable) {
        }

        // Source 2: Fallback Toncenter v3 native transactions if TonAPI yielded nothing or for redundancy
        if (collected.isEmpty()) {
            try {
                val req = Request.Builder()
                    .url("https://toncenter.com/api/v3/transactions?account=${Uri.encode(walletAddress)}&limit=$limit")
                    .header("Accept", "application/json")
                    .build()
                executeRequest(req).use { resp ->
                    if (resp.isSuccessful) {
                        val body = resp.body?.string().orEmpty()
                        collected.addAll(parseToncenterNativeTransactionsJson(body, walletAddress))
                    }
                }
            } catch (_: Throwable) {
            }
        }

        collected
            .distinctBy { "${it.txHash}|${it.comment}|${it.amountNano}" }
            .sortedByDescending { it.timestampSec }
    }

    /**
     * Direct lookup of a single TON event or blockchain transaction by hash (used for No-Memo verification
     * when paying from exchanges or bridges and pasting the transaction hash).
     */
    suspend fun fetchTransactionByHash(
        txHash: String,
        targetWallet: String
    ): TonTransactionItem? = withContext(Dispatchers.IO) {
        val cleanHash = txHash.trim()
        if (cleanHash.isBlank()) return@withContext null

        // Try TonAPI event endpoint first
        try {
            val req = Request.Builder()
                .url("https://tonapi.io/v2/events/${Uri.encode(cleanHash)}")
                .header("Accept", "application/json")
                .build()
            executeRequest(req).use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    val singleWrapped = JSONObject().put("events", JSONArray().put(JSONObject(body))).toString()
                    val parsed = parseTonApiEventsJson(singleWrapped, targetWallet).firstOrNull()
                    if (parsed != null) return@withContext parsed
                }
            }
        } catch (_: Throwable) {
        }

        // Fallback: TonAPI blockchain raw transaction endpoint
        try {
            val req = Request.Builder()
                .url("https://tonapi.io/v2/blockchain/transactions/${Uri.encode(cleanHash)}")
                .header("Accept", "application/json")
                .build()
            executeRequest(req).use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    val parsed = parseSingleTonApiBlockchainTxJson(body, targetWallet)
                    if (parsed != null) return@withContext parsed
                }
            }
        } catch (_: Throwable) {
        }

        null
    }

    internal fun parseSingleTonApiBlockchainTxJson(
        rawJson: String,
        targetWallet: String
    ): TonTransactionItem? {
        return try {
            val root = JSONObject(rawJson)
            val hash = root.optString("hash").trim()
            val aborted = root.optBoolean("aborted", false)
            val success = root.optBoolean("success", !aborted) && !aborted
            val utime = root.optLong("utime", 0L)
            val inMsg = root.optJSONObject("in_msg") ?: return null
            val dest = inMsg.optJSONObject("destination")?.optString("address").orEmpty()
            val src = inMsg.optJSONObject("source")?.optString("address").orEmpty()
            val amountNano = parseNanoAny(inMsg.opt("value"))
            val decodedBody = inMsg.optJSONObject("decoded_body")
            val comment = decodedBody?.optString("text")?.trim().orEmpty()
                .ifBlank { decodedBody?.optString("comment")?.trim().orEmpty() }
            if (hash.isNotBlank() && TonAddressUtils.isSameAddress(dest, targetWallet) && amountNano > 0L) {
                TonTransactionItem(
                    txHash = hash,
                    senderAddress = src,
                    recipientAddress = dest,
                    jettonMaster = "",
                    jettonSymbol = "GRAM",
                    amountNano = amountNano,
                    timestampSec = utime,
                    comment = comment,
                    isConfirmedOk = success,
                    isIncoming = true
                )
            } else {
                null
            }
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Parses TonAPI v2 events JSON for native incoming `TonTransfer` transactions (= GRAM).
     */
    internal fun parseTonApiEventsJson(rawJson: String, targetWallet: String): List<TonTransactionItem> {
        val result = mutableListOf<TonTransactionItem>()
        try {
            val root = JSONObject(rawJson)
            val events = root.optJSONArray("events") ?: return emptyList()
            for (i in 0 until events.length()) {
                val ev = events.optJSONObject(i) ?: continue
                if (ev.optBoolean("in_progress", false)) continue
                val eventId = ev.optString("event_id").trim()
                val timestampSec = ev.optLong("timestamp", 0L)
                val actions = ev.optJSONArray("actions") ?: continue
                for (j in 0 until actions.length()) {
                    val act = actions.optJSONObject(j) ?: continue
                    val type = act.optString("type")
                    val status = act.optString("status", "ok")
                    if (!type.equals("TonTransfer", ignoreCase = true)) continue
                    val tt = act.optJSONObject("TonTransfer") ?: continue
                    val recipientAddr = tt.optJSONObject("recipient")?.optString("address").orEmpty()
                    val senderAddr = tt.optJSONObject("sender")?.optString("address").orEmpty()
                    val amountNano = parseNanoAny(tt.opt("amount"))
                    val comment = tt.optString("comment").trim()

                    val isIncomingToTarget = TonAddressUtils.isSameAddress(recipientAddr, targetWallet)
                    if (isIncomingToTarget && amountNano > 0L) {
                        result.add(
                            TonTransactionItem(
                                txHash = eventId,
                                senderAddress = senderAddr,
                                recipientAddress = recipientAddr,
                                jettonMaster = "",
                                jettonSymbol = "GRAM",
                                amountNano = amountNano,
                                timestampSec = timestampSec,
                                comment = comment,
                                isConfirmedOk = status.equals("ok", ignoreCase = true),
                                isIncoming = true
                            )
                        )
                    }
                }
            }
        } catch (_: Throwable) {
        }
        return result
    }

    /**
     * Parses Toncenter v3 `/api/v3/transactions` JSON for native incoming TON (= GRAM) transfers.
     */
    internal fun parseToncenterNativeTransactionsJson(rawJson: String, targetWallet: String): List<TonTransactionItem> {
        val result = mutableListOf<TonTransactionItem>()
        try {
            val root = JSONObject(rawJson)
            val txs = root.optJSONArray("transactions") ?: return emptyList()
            for (i in 0 until txs.length()) {
                val tr = txs.optJSONObject(i) ?: continue
                val txHash = tr.optString("hash").trim()
                val aborted = tr.optJSONObject("description")?.optBoolean("aborted", false) ?: false
                val ts = tr.optLong("now", 0L)
                val inMsg = tr.optJSONObject("in_msg") ?: continue
                val dest = inMsg.optString("destination").trim()
                val src = inMsg.optString("source").trim()
                val amountNano = parseNanoAny(inMsg.opt("value"))
                val decoded = inMsg.optJSONObject("message_content")?.optJSONObject("decoded")
                val comment = decoded?.optString("comment")?.trim().orEmpty()
                    .ifBlank { decoded?.optString("text")?.trim().orEmpty() }

                if (txHash.isNotBlank() && TonAddressUtils.isSameAddress(dest, targetWallet) && amountNano > 0L) {
                    result.add(
                        TonTransactionItem(
                            txHash = txHash,
                            senderAddress = src,
                            recipientAddress = dest,
                            jettonMaster = "",
                            jettonSymbol = "GRAM",
                            amountNano = amountNano,
                            timestampSec = ts,
                            comment = comment,
                            isConfirmedOk = !aborted,
                            isIncoming = true
                        )
                    )
                }
            }
        } catch (_: Throwable) {
        }
        return result
    }

    /**
     * Builds a 100% genuine TonAPI v2 `TonTransfer` event JSON payload for the Admin Sandbox,
     * so sandbox deposits execute the exact same JSON parser, matcher, anti-replay and billing pipeline
     * as mainnet transactions.
     */
    fun buildSandboxTonApiEventJson(
        eventId: String,
        recipientWallet: String,
        senderWallet: String,
        amountNano: Long,
        comment: String,
        isConfirmedOk: Boolean,
        timestampSec: Long
    ): String {
        val senderObj = JSONObject().put("address", TonAddressUtils.normalizeToRaw(senderWallet).ifBlank { senderWallet })
        val recipientObj = JSONObject().put("address", TonAddressUtils.normalizeToRaw(recipientWallet).ifBlank { recipientWallet })
        val tonTransferObj = JSONObject()
            .put("sender", senderObj)
            .put("recipient", recipientObj)
            .put("amount", amountNano.toString())
            .put("comment", comment.trim())

        val actionObj = JSONObject()
            .put("type", "TonTransfer")
            .put("status", if (isConfirmedOk) "ok" else "failed")
            .put("TonTransfer", tonTransferObj)

        val eventObj = JSONObject()
            .put("event_id", eventId)
            .put("timestamp", timestampSec)
            .put("in_progress", false)
            .put("actions", JSONArray().put(actionObj))

        return JSONObject()
            .put("events", JSONArray().put(eventObj))
            .toString()
    }

    /**
     * Pure matcher verifying whether an on-chain (or sandbox TonAPI-formatted) transaction satisfies `order`:
     *  1) Standard Memo match (`comment == order.memoTag`, >= 99.5% amount)
     *  2) No-Memo User TX Hash match (`txHash == order.userTxHash`, >= 99.5% amount)
     *  3) No-Memo Sender Address match (`sender == order.expectedSenderAddress`, >= 99.5% amount)
     *  4) No-Memo Unique Exact Micro-Amount match (`comment.isBlank() && amountNano == order.amountGramNano`)
     */
    fun findMatchingTransactionForOrder(
        order: CryptoOrder,
        transactions: List<TonTransactionItem>
    ): TonTransactionItem? {
        if (order.amountGramNano <= 0L) return null
        val orderCreatedSec = (order.createdAtEpochMs / 1000L) - 120L
        val computed995 = (order.amountGramNano * 995L) / 1000L
        val minAcceptedNano = if (order.amountGramNano < 200L) order.amountGramNano else computed995.coerceAtLeast(1L)

        val candidates = transactions.filter { tx ->
            tx.isConfirmedOk &&
                tx.isIncoming &&
                tx.txHash.isNotBlank() &&
                TonAddressUtils.isSameAddress(tx.recipientAddress, order.walletAddress) &&
                (orderCreatedSec <= 0L || tx.timestampSec == 0L || tx.timestampSec >= orderCreatedSec)
        }

        // Priority 1: Memo match
        val expectedMemo = order.memoTag.trim()
        if (expectedMemo.isNotBlank()) {
            candidates.firstOrNull { tx ->
                tx.comment.trim().equals(expectedMemo, ignoreCase = true) &&
                    tx.amountNano >= minAcceptedNano
            }?.let { return it }
        }

        // Priority 2: User-supplied Transaction Hash (for Ethereum bridges / exchanges without Memo)
        val expectedHash = order.userTxHash.trim()
        if (expectedHash.isNotBlank()) {
            candidates.firstOrNull { tx ->
                tx.txHash.trim().equals(expectedHash, ignoreCase = true) &&
                    tx.amountNano >= minAcceptedNano
            }?.let { return it }
        }

        // Priority 3: User-supplied Sender Wallet Address (for external wallets / bridges without Memo)
        val expectedSender = order.expectedSenderAddress.trim()
        if (expectedSender.isNotBlank()) {
            candidates.firstOrNull { tx ->
                TonAddressUtils.isSameAddress(tx.senderAddress, expectedSender) &&
                    tx.amountNano >= minAcceptedNano
            }?.let { return it }
        }

        // Priority 4: No-Memo Unique Exact Micro-Amount fingerprint
        candidates.firstOrNull { tx ->
            tx.comment.isBlank() && tx.amountNano == order.amountGramNano
        }?.let { return it }

        return null
    }

    private fun parseNanoAny(raw: Any?): Long {
        return when (raw) {
            is Number -> raw.toLong()
            is String -> raw.trim().toLongOrNull() ?: 0L
            else -> 0L
        }
    }
}
