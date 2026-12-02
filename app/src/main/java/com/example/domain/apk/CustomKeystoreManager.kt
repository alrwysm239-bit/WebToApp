package com.example.domain.apk

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.math.BigInteger
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.PKCS8EncodedKeySpec
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Manages custom Android signing keystores (.jks / .p12 / .bks), on-device JKS generation,
 * AES-GCM encrypted persistence backed by AndroidKeyStore, and SHA-1 / SHA-256 fingerprints.
 */
object CustomKeystoreManager {

    private const val JKS_MAGIC = 0xFEEDFEED.toInt()
    private const val JKS_VERSION_2 = 2
    private const val JKS_WHITENER = "Mighty Aphrodite"
    private const val JKS_ENTRY_PRIVATE_KEY = 1
    private const val JKS_ENTRY_TRUSTED_CERT = 2
    private const val SUN_KEY_PROTECTOR_OID = "1.3.6.1.4.1.42.2.17.1.1"
    private const val ANDROID_KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val VAULT_KEY_ALIAS = "webforge_custom_signing_vault_v1"
    private const val VAULT_FILE_NAME = "custom_keystore.vault"
    private const val GCM_IV_LEN = 12
    private const val GCM_TAG_BITS = 128

    data class SigningIdentity(
        val keyPair: KeyPair,
        val certDer: ByteArray,
        val alias: String,
        val subjectDn: String,
        val sha1Fingerprint: String,
        val sha256Fingerprint: String,
        val isCustom: Boolean,
    )

    data class SavedKeystoreInfo(
        val hasCustomKeystore: Boolean = false,
        val useCustomSigning: Boolean = false,
        val alias: String = "",
        val subjectDn: String = "",
        val sha1: String = "",
        val sha256: String = "",
        val defaultSha1: String = "",
        val defaultSha256: String = "",
    )

    data class JksParsedKeyEntry(
        val alias: String,
        val privateKey: PrivateKey,
        val certChainDer: List<ByteArray>,
    )

    fun vaultFile(context: Context): File {
        val dir = File(context.filesDir, "signing")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, VAULT_FILE_NAME)
    }

    fun getStatusInfo(context: Context): SavedKeystoreInfo {
        val defaultIdentity = ApkSignerAndPackager.inspectOrCreateDefaultIdentity(
            File(context.filesDir, "signing"),
        )
        val defaultSha1 = computeCertFingerprint(defaultIdentity.second, "SHA-1")
        val defaultSha256 = computeCertFingerprint(defaultIdentity.second, "SHA-256")

        val customLoaded = runCatching { loadVaultPayload(context) }.getOrNull()
        if (customLoaded == null) {
            return SavedKeystoreInfo(
                hasCustomKeystore = false,
                useCustomSigning = false,
                defaultSha1 = defaultSha1,
                defaultSha256 = defaultSha256,
            )
        }
        return SavedKeystoreInfo(
            hasCustomKeystore = true,
            useCustomSigning = customLoaded.useCustomSigning,
            alias = customLoaded.identity.alias,
            subjectDn = customLoaded.identity.subjectDn,
            sha1 = customLoaded.identity.sha1Fingerprint,
            sha256 = customLoaded.identity.sha256Fingerprint,
            defaultSha1 = defaultSha1,
            defaultSha256 = defaultSha256,
        )
    }

    fun importAndSaveKeystore(
        context: Context,
        keystoreBytes: ByteArray,
        storePassword: String,
        requestedAlias: String?,
        keyPassword: String?,
        enableImmediately: Boolean = true,
    ): Result<SavedKeystoreInfo> = runCatching {
        val effectiveKeyPass = if (keyPassword.isNullOrEmpty()) storePassword else keyPassword
        val identity = loadSigningIdentityFromBytes(
            keystoreBytes = keystoreBytes,
            storePassword = storePassword,
            requestedAlias = requestedAlias,
            keyPassword = effectiveKeyPass,
        )
        // Re-encode normalized JKS or keep original bytes if already JKS/PKCS12
        saveVaultPayload(
            context = context,
            keystoreBytes = keystoreBytes,
            storePassword = storePassword,
            alias = identity.alias,
            keyPassword = effectiveKeyPass,
            useCustomSigning = enableImmediately,
        )
        getStatusInfo(context)
    }

    fun generateAndSaveNewJks(
        context: Context,
        alias: String,
        commonName: String,
        organization: String,
        country: String,
        validityYears: Int,
        storePassword: String,
        keyPassword: String,
    ): Result<Pair<SavedKeystoreInfo, ByteArray>> = runCatching {
        require(alias.isNotBlank()) { "Key alias cannot be blank" }
        require(storePassword.length >= 6) { "Keystore password must be at least 6 characters" }
        val effectiveKeyPass = keyPassword.ifBlank { storePassword }
        require(effectiveKeyPass.length >= 6) { "Key password must be at least 6 characters" }

        val jksBytes = generateJksBytes(
            alias = alias.trim(),
            commonName = commonName.trim().ifBlank { "WebForge App" },
            organization = organization.trim().ifBlank { "WebForge" },
            country = country.trim().take(2).ifBlank { "US" },
            validityYears = validityYears.coerceIn(1, 50),
            storePassword = storePassword,
            keyPassword = effectiveKeyPass,
        )
        saveVaultPayload(
            context = context,
            keystoreBytes = jksBytes,
            storePassword = storePassword,
            alias = alias.trim().lowercase(Locale.US),
            keyPassword = effectiveKeyPass,
            useCustomSigning = true,
        )
        getStatusInfo(context) to jksBytes
    }

    fun setUseCustomSigning(context: Context, enabled: Boolean): Result<SavedKeystoreInfo> = runCatching {
        val existing = loadVaultRecord(context) ?: error("No custom keystore saved")
        val updated = existing.copy(useCustomSigning = enabled)
        writeEncryptedVault(context, updated)
        getStatusInfo(context)
    }

    fun clearCustomKeystore(context: Context): SavedKeystoreInfo {
        runCatching { vaultFile(context).delete() }
        return getStatusInfo(context)
    }

    fun exportSavedKeystoreBytes(context: Context): ByteArray? =
        runCatching { loadVaultRecord(context)?.keystoreBytes }.getOrNull()

    fun loadActiveSigningIdentityIfEnabled(context: Context): SigningIdentity? {
        val loaded = runCatching { loadVaultPayload(context) }.getOrNull() ?: return null
        return if (loaded.useCustomSigning) loaded.identity else null
    }

    fun loadSigningIdentityFromBytes(
        keystoreBytes: ByteArray,
        storePassword: String,
        requestedAlias: String? = null,
        keyPassword: String = storePassword,
    ): SigningIdentity {
        if (isJksFormat(keystoreBytes)) {
            val parsed = parseJksPrivateKey(
                jksBytes = keystoreBytes,
                storePassword = storePassword,
                requestedAlias = requestedAlias,
                keyPassword = keyPassword,
            )
            val leafDer = parsed.certChainDer.firstOrNull()
                ?: error("Keystore entry '${parsed.alias}' has no X.509 certificate")
            val x509 = CertificateFactory.getInstance("X.509")
                .generateCertificate(ByteArrayInputStream(leafDer)) as X509Certificate
            return SigningIdentity(
                keyPair = KeyPair(x509.publicKey, parsed.privateKey),
                certDer = leafDer,
                alias = parsed.alias,
                subjectDn = x509.subjectX500Principal?.name ?: x509.subjectDN?.name ?: "CN=Custom",
                sha1Fingerprint = computeCertFingerprint(leafDer, "SHA-1"),
                sha256Fingerprint = computeCertFingerprint(leafDer, "SHA-256"),
                isCustom = true,
            )
        }

        // Try standard KeyStore providers (PKCS12, BKS, JKS if available on desktop JVM)
        val typesToTry = listOf("PKCS12", "JKS", "BKS")
        var lastError: Throwable? = null
        for (ksType in typesToTry) {
            try {
                val ks = KeyStore.getInstance(ksType)
                ks.load(ByteArrayInputStream(keystoreBytes), storePassword.toCharArray())
                val aliases = ks.aliases().toList()
                val chosenAlias = when {
                    !requestedAlias.isNullOrBlank() && ks.isKeyEntry(requestedAlias) -> requestedAlias
                    !requestedAlias.isNullOrBlank() && ks.isKeyEntry(requestedAlias.lowercase(Locale.US)) ->
                        requestedAlias.lowercase(Locale.US)
                    else -> aliases.firstOrNull { ks.isKeyEntry(it) }
                } ?: error("No private key entry found in keystore")

                val passChars = keyPassword.toCharArray()
                val priv = (ks.getKey(chosenAlias, passChars) ?: ks.getKey(chosenAlias, storePassword.toCharArray())) as? PrivateKey
                    ?: error("Private key could not be decrypted for alias '$chosenAlias'")
                val cert = ks.getCertificate(chosenAlias) as? X509Certificate
                    ?: error("Certificate missing for alias '$chosenAlias'")
                val der = cert.encoded
                return SigningIdentity(
                    keyPair = KeyPair(cert.publicKey, priv),
                    certDer = der,
                    alias = chosenAlias,
                    subjectDn = cert.subjectX500Principal?.name ?: cert.subjectDN?.name ?: "CN=Custom",
                    sha1Fingerprint = computeCertFingerprint(der, "SHA-1"),
                    sha256Fingerprint = computeCertFingerprint(der, "SHA-256"),
                    isCustom = true,
                )
            } catch (t: Throwable) {
                lastError = t
            }
        }
        throw IllegalArgumentException(
            lastError?.localizedMessage ?: "Unsupported or invalid keystore / password",
            lastError,
        )
    }

    fun generateJksBytes(
        alias: String,
        commonName: String,
        organization: String = "WebForge",
        country: String = "US",
        validityYears: Int = 25,
        storePassword: String,
        keyPassword: String = storePassword,
    ): ByteArray {
        val kpg = KeyPairGenerator.getInstance("RSA")
        kpg.initialize(2048)
        val keyPair = kpg.generateKeyPair()
        val certDer = buildSelfSignedX509Certificate(
            keyPair = keyPair,
            commonName = commonName,
            organization = organization,
            country = country,
            validityDays = validityYears.toLong() * 365L,
        )
        return encodeJksSingleKey(
            alias = alias,
            privateKey = keyPair.private,
            certChainDer = listOf(certDer),
            storePassword = storePassword,
            keyPassword = keyPassword,
        )
    }

    /**
     * Pure-Kotlin Sun JKS (v2) writer compatible with desktop `keytool`, Gradle, and `apksigner`.
     */
    fun encodeJksSingleKey(
        alias: String,
        privateKey: PrivateKey,
        certChainDer: List<ByteArray>,
        storePassword: String,
        keyPassword: String,
    ): ByteArray {
        val cleanAlias = alias.trim().lowercase(Locale.US).ifBlank { "release" }
        val protectedKeyDer = protectPrivateKeySunFormat(privateKey.encoded, keyPassword)

        val bodyOut = ByteArrayOutputStream()
        DataOutputStream(bodyOut).use { dos ->
            dos.writeInt(JKS_MAGIC)
            dos.writeInt(JKS_VERSION_2)
            dos.writeInt(1) // 1 entry
            dos.writeInt(JKS_ENTRY_PRIVATE_KEY)
            dos.writeUTF(cleanAlias)
            dos.writeLong(System.currentTimeMillis())
            dos.writeInt(protectedKeyDer.size)
            dos.write(protectedKeyDer)
            dos.writeInt(certChainDer.size)
            certChainDer.forEach { certDer ->
                dos.writeUTF("X.509")
                dos.writeInt(certDer.size)
                dos.write(certDer)
            }
        }
        val bodyBytes = bodyOut.toByteArray()
        val integrityDigest = computeJksStoreDigest(storePassword, bodyBytes)
        return bodyBytes + integrityDigest
    }

    /**
     * Pure-Kotlin Sun JKS (v2) parser that reads `.jks` keystores directly on Android without requiring
     * a JVM SunJKS KeyStoreSpi provider.
     */
    fun parseJksPrivateKey(
        jksBytes: ByteArray,
        storePassword: String,
        requestedAlias: String? = null,
        keyPassword: String = storePassword,
    ): JksParsedKeyEntry {
        require(jksBytes.size >= 32) { "Keystore file is too small" }
        val payloadWithoutDigest = jksBytes.copyOfRange(0, jksBytes.size - 20)
        val storedDigest = jksBytes.copyOfRange(jksBytes.size - 20, jksBytes.size)
        val expectedDigest = computeJksStoreDigest(storePassword, payloadWithoutDigest)
        require(MessageDigest.isEqual(storedDigest, expectedDigest)) {
            "Keystore tampered with, or keystore password was incorrect"
        }

        val dis = DataInputStream(ByteArrayInputStream(payloadWithoutDigest))
        val magic = dis.readInt()
        require(magic == JKS_MAGIC) { "Invalid JKS magic header" }
        val version = dis.readInt()
        require(version == 1 || version == 2) { "Unsupported JKS version: $version" }
        val count = dis.readInt()
        require(count > 0) { "Keystore contains no entries" }

        val targetAlias = requestedAlias?.trim()?.lowercase(Locale.US)
        val foundKeys = mutableListOf<Triple<String, ByteArray, List<ByteArray>>>()

        for (i in 0 until count) {
            val tag = dis.readInt()
            val entryAlias = dis.readUTF()
            dis.readLong() // timestamp
            when (tag) {
                JKS_ENTRY_PRIVATE_KEY -> {
                    val encLen = dis.readInt()
                    val encKeyInfo = ByteArray(encLen)
                    dis.readFully(encKeyInfo)
                    val chainLen = dis.readInt()
                    val chain = ArrayList<ByteArray>(chainLen)
                    for (c in 0 until chainLen) {
                        if (version == 2) dis.readUTF() // certType e.g. X.509
                        val certLen = dis.readInt()
                        val certBytes = ByteArray(certLen)
                        dis.readFully(certBytes)
                        chain.add(certBytes)
                    }
                    foundKeys.add(Triple(entryAlias, encKeyInfo, chain))
                }
                JKS_ENTRY_TRUSTED_CERT -> {
                    if (version == 2) dis.readUTF()
                    val certLen = dis.readInt()
                    val skip = ByteArray(certLen)
                    dis.readFully(skip)
                }
                else -> error("Unrecognized JKS entry tag: $tag")
            }
        }

        val chosen = if (!targetAlias.isNullOrBlank()) {
            foundKeys.firstOrNull { it.first.equals(targetAlias, ignoreCase = true) }
                ?: error("Alias '$requestedAlias' not found in keystore (available: ${foundKeys.joinToString { it.first }})")
        } else {
            foundKeys.firstOrNull() ?: error("No private key entry in keystore")
        }

        val pkcs8Bytes = unprotectPrivateKeySunFormat(chosen.second, keyPassword)
        val privateKey = decodePrivateKeyPkcs8(pkcs8Bytes)
        return JksParsedKeyEntry(
            alias = chosen.first,
            privateKey = privateKey,
            certChainDer = chosen.third,
        )
    }

    fun isJksFormat(bytes: ByteArray): Boolean {
        if (bytes.size < 8) return false
        val magic = ((bytes[0].toInt() and 0xFF) shl 24) or
            ((bytes[1].toInt() and 0xFF) shl 16) or
            ((bytes[2].toInt() and 0xFF) shl 8) or
            (bytes[3].toInt() and 0xFF)
        return magic == JKS_MAGIC
    }

    fun computeCertFingerprint(certDer: ByteArray, algorithm: String): String {
        val digest = MessageDigest.getInstance(algorithm).digest(certDer)
        return digest.joinToString(":") { b -> "%02X".format(Locale.US, b.toInt() and 0xFF) }
    }

    // --- JKS KeyProtector Encryption / Decryption (OID 1.3.6.1.4.1.42.2.17.1.1) ---

    private fun protectPrivateKeySunFormat(plainPkcs8: ByteArray, keyPassword: String): ByteArray {
        val passwdBytes = jksPasswordToUtf16Be(keyPassword)
        val salt = ByteArray(20).also { SecureRandom().nextBytes(it) }
        val xorStream = generateJksKeystream(passwdBytes, salt, plainPkcs8.size)
        val encKey = ByteArray(plainPkcs8.size) { idx ->
            (plainPkcs8[idx].toInt() xor xorStream[idx].toInt()).toByte()
        }
        val checkDigest = MessageDigest.getInstance("SHA-1").apply {
            update(passwdBytes)
            update(plainPkcs8)
        }.digest()
        val protectedBlob = salt + encKey + checkDigest

        // Wrap in DER EncryptedPrivateKeyInfo
        val algId = derSeq(derOid(SUN_KEY_PROTECTOR_OID) + derNull())
        return derSeq(algId + derOctetString(protectedBlob))
    }

    private fun unprotectPrivateKeySunFormat(encryptedPrivateKeyInfoDer: ByteArray, keyPassword: String): ByteArray {
        val children = readDerChildren(encryptedPrivateKeyInfoDer)
        require(children.size >= 2) { "Malformed EncryptedPrivateKeyInfo ASN.1" }
        val protectedBlob = stripDerTagAndLen(children[1])
        require(protectedBlob.size > 40) { "Protected JKS key blob is truncated" }

        val salt = protectedBlob.copyOfRange(0, 20)
        val cipherKey = protectedBlob.copyOfRange(20, protectedBlob.size - 20)
        val storedCheck = protectedBlob.copyOfRange(protectedBlob.size - 20, protectedBlob.size)

        val passwdBytes = jksPasswordToUtf16Be(keyPassword)
        val xorStream = generateJksKeystream(passwdBytes, salt, cipherKey.size)
        val plain = ByteArray(cipherKey.size) { idx ->
            (cipherKey[idx].toInt() xor xorStream[idx].toInt()).toByte()
        }
        val actualCheck = MessageDigest.getInstance("SHA-1").apply {
            update(passwdBytes)
            update(plain)
        }.digest()
        require(MessageDigest.isEqual(storedCheck, actualCheck)) {
            "Cannot recover private key — wrong key password"
        }
        return plain
    }

    private fun generateJksKeystream(passwdBytes: ByteArray, salt: ByteArray, targetLen: Int): ByteArray {
        val md = MessageDigest.getInstance("SHA-1")
        val numRounds = (targetLen + 19) / 20
        val out = ByteArrayOutputStream(numRounds * 20)
        var digest = salt
        for (round in 0 until numRounds) {
            md.reset()
            md.update(passwdBytes)
            md.update(digest)
            digest = md.digest()
            out.write(digest)
        }
        return out.toByteArray()
    }

    private fun computeJksStoreDigest(storePassword: String, jksBody: ByteArray): ByteArray {
        val md = MessageDigest.getInstance("SHA-1")
        md.update(jksPasswordToUtf16Be(storePassword))
        md.update(JKS_WHITENER.toByteArray(Charsets.UTF_8))
        md.update(jksBody)
        return md.digest()
    }

    private fun jksPasswordToUtf16Be(password: String): ByteArray {
        val out = ByteArray(password.length * 2)
        for (i in password.indices) {
            val code = password[i].code
            out[i * 2] = ((code shr 8) and 0xFF).toByte()
            out[i * 2 + 1] = (code and 0xFF).toByte()
        }
        return out
    }

    private fun decodePrivateKeyPkcs8(pkcs8: ByteArray): PrivateKey {
        val spec = PKCS8EncodedKeySpec(pkcs8)
        for (alg in listOf("RSA", "EC", "DSA")) {
            val k = runCatching { KeyFactory.getInstance(alg).generatePrivate(spec) }.getOrNull()
            if (k != null) return k
        }
        error("Unsupported private key algorithm in keystore")
    }

    // --- AndroidKeyStore AES-GCM Encrypted Vault ---

    private data class VaultRecord(
        val keystoreBytes: ByteArray,
        val storePassword: String,
        val alias: String,
        val keyPassword: String,
        val useCustomSigning: Boolean,
    )

    private data class LoadedVaultPayload(
        val identity: SigningIdentity,
        val useCustomSigning: Boolean,
    )

    private fun saveVaultPayload(
        context: Context,
        keystoreBytes: ByteArray,
        storePassword: String,
        alias: String,
        keyPassword: String,
        useCustomSigning: Boolean,
    ) {
        val record = VaultRecord(keystoreBytes, storePassword, alias, keyPassword, useCustomSigning)
        writeEncryptedVault(context, record)
    }

    private fun loadVaultPayload(context: Context): LoadedVaultPayload? {
        val rec = loadVaultRecord(context) ?: return null
        val identity = loadSigningIdentityFromBytes(
            keystoreBytes = rec.keystoreBytes,
            storePassword = rec.storePassword,
            requestedAlias = rec.alias,
            keyPassword = rec.keyPassword,
        )
        return LoadedVaultPayload(identity, rec.useCustomSigning)
    }

    private fun writeEncryptedVault(context: Context, record: VaultRecord) {
        val json = JSONObject().apply {
            put("ksB64", Base64.encodeToString(record.keystoreBytes, Base64.NO_WRAP))
            put("storePass", record.storePassword)
            put("alias", record.alias)
            put("keyPass", record.keyPassword)
            put("enabled", record.useCustomSigning)
        }.toString().toByteArray(Charsets.UTF_8)

        val encrypted = encryptWithVaultKey(json)
        vaultFile(context).writeBytes(encrypted)
    }

    private fun loadVaultRecord(context: Context): VaultRecord? {
        val f = vaultFile(context)
        if (!f.exists()) return null
        val blob = f.readBytes()
        if (blob.isEmpty()) return null
        val plainJson = decryptWithVaultKey(blob).toString(Charsets.UTF_8)
        val obj = JSONObject(plainJson)
        return VaultRecord(
            keystoreBytes = Base64.decode(obj.getString("ksB64"), Base64.DEFAULT),
            storePassword = obj.getString("storePass"),
            alias = obj.optString("alias", ""),
            keyPassword = obj.optString("keyPass", obj.getString("storePass")),
            useCustomSigning = obj.optBoolean("enabled", true),
        )
    }

    internal fun encryptWithVaultKey(plain: ByteArray, fallbackKey: SecretKey? = null): ByteArray {
        val secretKey = fallbackKey ?: getOrCreateAndroidVaultKey()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val iv = cipher.iv
        val ct = cipher.doFinal(plain)
        return byteArrayOf(1, iv.size.toByte()) + iv + ct
    }

    internal fun decryptWithVaultKey(blob: ByteArray, fallbackKey: SecretKey? = null): ByteArray {
        require(blob.size > 4 && blob[0] == 1.toByte()) { "Unsupported vault format" }
        val ivLen = blob[1].toInt() and 0xFF
        val iv = blob.copyOfRange(2, 2 + ivLen)
        val ct = blob.copyOfRange(2 + ivLen, blob.size)
        val secretKey = fallbackKey ?: getOrCreateAndroidVaultKey()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(ct)
    }

    private fun getOrCreateAndroidVaultKey(): SecretKey {
        return try {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE_PROVIDER)
            ks.load(null)
            (ks.getKey(VAULT_KEY_ALIAS, null) as? SecretKey) ?: run {
                val kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE_PROVIDER)
                kg.init(
                    KeyGenParameterSpec.Builder(
                        VAULT_KEY_ALIAS,
                        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                    )
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setKeySize(256)
                        .build(),
                )
                kg.generateKey()
            }
        } catch (_: Throwable) {
            // Deterministic JVM-test fallback when AndroidKeyStore provider is unavailable
            val digest = MessageDigest.getInstance("SHA-256").digest("WebForgeLocalVaultKeyV1".toByteArray())
            SecretKeySpec(digest, "AES")
        }
    }

    // --- X.509 Self-Signed Certificate Builder & Minimal DER Helpers ---

    private fun buildSelfSignedX509Certificate(
        keyPair: KeyPair,
        commonName: String,
        organization: String,
        country: String,
        validityDays: Long,
    ): ByteArray {
        val safeCn = commonName.replace(Regex("[^a-zA-Z0-9 _.-]"), "").ifBlank { "WebForge App" }.take(48)
        val safeOrg = organization.replace(Regex("[^a-zA-Z0-9 _.-]"), "").ifBlank { "WebForge" }.take(48)
        val safeCountry = country.uppercase(Locale.US).replace(Regex("[^A-Z]"), "").take(2).ifBlank { "US" }

        val serial = BigInteger.valueOf((System.currentTimeMillis() and 0x7FFFFFFFL).coerceAtLeast(1L))
        val sigAlg = derSeq(derOid("1.2.840.113549.1.1.11") + derNull()) // sha256WithRSAEncryption
        val name = derSeq(
            derSet(derSeq(derOid("2.5.4.6") + derPrintableString(safeCountry))) +
                derSet(derSeq(derOid("2.5.4.10") + derUtf8String(safeOrg))) +
                derSet(derSeq(derOid("2.5.4.3") + derUtf8String(safeCn))),
        )
        val now = Date(System.currentTimeMillis() - 86_400_000L)
        val future = Date(System.currentTimeMillis() + validityDays * 86_400_000L)
        val fmt = SimpleDateFormat("yyMMddHHmmss'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        val validity = derSeq(derUtcTime(fmt.format(now)) + derUtcTime(fmt.format(future)))

        val tbs = derSeq(
            derExplicitTag(0, derInt(2)) +
                derBigInt(serial) +
                sigAlg +
                name +
                validity +
                name +
                keyPair.public.encoded,
        )
        val sig = Signature.getInstance("SHA256withRSA").run {
            initSign(keyPair.private)
            update(tbs)
            sign()
        }
        return derSeq(tbs + sigAlg + derBitString(sig))
    }

    private fun derTag(tag: Int, content: ByteArray): ByteArray {
        val len = content.size
        val lenBytes = when {
            len < 128 -> byteArrayOf(len.toByte())
            len <= 0xFF -> byteArrayOf(0x81.toByte(), len.toByte())
            len <= 0xFFFF -> byteArrayOf(0x82.toByte(), (len shr 8).toByte(), len.toByte())
            else -> byteArrayOf(0x83.toByte(), (len shr 16).toByte(), (len shr 8).toByte(), len.toByte())
        }
        return byteArrayOf(tag.toByte()) + lenBytes + content
    }

    private fun derSeq(content: ByteArray) = derTag(0x30, content)
    private fun derSet(content: ByteArray) = derTag(0x31, content)
    private fun derExplicitTag(num: Int, content: ByteArray) = derTag(0xA0 or num, content)
    private fun derNull() = byteArrayOf(0x05, 0x00)
    private fun derInt(v: Int) = derTag(0x02, BigInteger.valueOf(v.toLong()).toByteArray())
    private fun derBigInt(v: BigInteger) = derTag(0x02, v.toByteArray())
    private fun derOctetString(b: ByteArray) = derTag(0x04, b)
    private fun derBitString(b: ByteArray) = derTag(0x03, byteArrayOf(0x00) + b)
    private fun derUtf8String(s: String) = derTag(0x0C, s.toByteArray(Charsets.UTF_8))
    private fun derPrintableString(s: String) = derTag(0x13, s.toByteArray(Charsets.US_ASCII))
    private fun derUtcTime(s: String) = derTag(0x17, s.toByteArray(Charsets.US_ASCII))

    private fun derOid(oid: String): ByteArray {
        val parts = oid.split('.').map { it.toInt() }
        val out = ByteArrayOutputStream()
        out.write(parts[0] * 40 + parts[1])
        for (i in 2 until parts.size) {
            var v = parts[i]
            val stack = ArrayDeque<Int>()
            stack.addFirst(v and 0x7F)
            v = v ushr 7
            while (v > 0) {
                stack.addFirst((v and 0x7F) or 0x80)
                v = v ushr 7
            }
            stack.forEach { out.write(it) }
        }
        return derTag(0x06, out.toByteArray())
    }

    private fun readDerChildren(tlv: ByteArray): List<ByteArray> {
        var idx = 1
        val lenByte = tlv[idx++].toInt() and 0xFF
        if ((lenByte and 0x80) != 0) idx += (lenByte and 0x7F)
        val list = mutableListOf<ByteArray>()
        while (idx < tlv.size) {
            val start = idx
            idx++
            val lb = tlv[idx++].toInt() and 0xFF
            val len = if ((lb and 0x80) == 0) lb else {
                val count = lb and 0x7F
                var acc = 0
                repeat(count) { acc = (acc shl 8) or (tlv[idx++].toInt() and 0xFF) }
                acc
            }
            val end = idx + len
            list.add(tlv.copyOfRange(start, end))
            idx = end
        }
        return list
    }

    private fun stripDerTagAndLen(tlv: ByteArray): ByteArray {
        var idx = 1
        val lb = tlv[idx++].toInt() and 0xFF
        val len = if ((lb and 0x80) == 0) lb else {
            val count = lb and 0x7F
            var acc = 0
            repeat(count) { acc = (acc shl 8) or (tlv[idx++].toInt() and 0xFF) }
            acc
        }
        return tlv.copyOfRange(idx, idx + len)
    }
}
