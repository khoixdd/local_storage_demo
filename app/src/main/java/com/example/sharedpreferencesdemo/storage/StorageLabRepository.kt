package com.example.sharedpreferencesdemo.storage

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.dataStoreFile
import androidx.datastore.tink.AeadSerializer
import com.example.sharedpreferencesdemo.model.DemoSecret
import com.example.sharedpreferencesdemo.model.InspectionResult
import com.example.sharedpreferencesdemo.model.StorageMode
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeyTemplate
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.PredefinedAeadParameters
import com.google.crypto.tink.integration.android.AndroidKeysetManager
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import com.google.crypto.tink.aead.AeadConfig

class StorageLabRepository private constructor(
    context: Context,
) {

    private val appContext =
        context.applicationContext

    private val dataStoreScope =
        CoroutineScope(
            SupervisorJob() + Dispatchers.IO,
        )

    private val sharedPreferences by lazy {
        appContext.getSharedPreferences(
            SHARED_PREFS_FILE_NAME,
            Context.MODE_PRIVATE,
        )
    }

    private val plainDataStore: DataStore<DemoSecret> by lazy {
        createDataStore(
            fileName = PLAIN_DATASTORE_FILE_NAME,
            serializer = DemoSecretSerializer,
        )
    }

    private val encryptedDataStore: DataStore<DemoSecret> by lazy {
        createDataStore(
            fileName = ENCRYPTED_DATASTORE_FILE_NAME,
            serializer = createEncryptedSerializer(),
        )
    }

    suspend fun save(
        mode: StorageMode,
        secret: DemoSecret,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            when (mode) {
                StorageMode.SHARED_PREFERENCES -> {
                    val success = sharedPreferences
                        .edit()
                        .putString(
                            KEY_USERNAME,
                            secret.username,
                        )
                        .putString(
                            KEY_REFRESH_TOKEN,
                            secret.refreshToken,
                        )
                        .putString(
                            KEY_ACCOUNT_TIER,
                            secret.accountTier,
                        )
                        .commit()

                    check(success) {
                        "SharedPreferences commit failed."
                    }
                }

                StorageMode.PLAIN_DATASTORE -> {
                    plainDataStore.updateData {
                        secret
                    }
                }

                StorageMode.ENCRYPTED_DATASTORE -> {
                    encryptedDataStore.updateData {
                        secret
                    }
                }
            }

            Unit
        }
    }

    suspend fun read(
        mode: StorageMode,
    ): Result<DemoSecret> = withContext(Dispatchers.IO) {
        runCatching {
            when (mode) {
                StorageMode.SHARED_PREFERENCES -> {
                    DemoSecret(
                        username = sharedPreferences
                            .getString(
                                KEY_USERNAME,
                                "",
                            )
                            .orEmpty(),

                        refreshToken = sharedPreferences
                            .getString(
                                KEY_REFRESH_TOKEN,
                                "",
                            )
                            .orEmpty(),

                        accountTier = sharedPreferences
                            .getString(
                                KEY_ACCOUNT_TIER,
                                "",
                            )
                            .orEmpty(),
                    )
                }

                StorageMode.PLAIN_DATASTORE -> {
                    plainDataStore.data.first()
                }

                StorageMode.ENCRYPTED_DATASTORE -> {
                    encryptedDataStore.data.first()
                }
            }
        }
    }

    suspend fun clear(
        mode: StorageMode,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            when (mode) {
                StorageMode.SHARED_PREFERENCES -> {
                    val success = sharedPreferences
                        .edit()
                        .clear()
                        .commit()

                    check(success) {
                        "SharedPreferences clear failed."
                    }
                }

                StorageMode.PLAIN_DATASTORE -> {
                    plainDataStore.updateData {
                        DemoSecret.EMPTY
                    }
                }

                StorageMode.ENCRYPTED_DATASTORE -> {
                    encryptedDataStore.updateData {
                        DemoSecret.EMPTY
                    }
                }
            }

            Unit
        }
    }

    /**
     * Read the backing file directly for seminar purposes.
     *
     * You should not access DataStore backing files directly
     * in a production application.
     */
    suspend fun inspect(
        mode: StorageMode,
        expectedToken: String,
    ): Result<InspectionResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val file = backingFileFor(mode)

                check(file.exists()) {
                    "Backing file does not exist. Save data first."
                }

                val bytes = file.readBytes()
                val tokenBytes =
                    expectedToken.toByteArray(Charsets.UTF_8)

                InspectionResult(
                    relativePath = relativePathFor(mode),
                    fileSizeBytes = bytes.size.toLong(),
                    tokenVisible =
                        bytes.containsSequence(tokenBytes),
                    rawPreview = createRawPreview(
                        mode = mode,
                        bytes = bytes,
                    ),
                )
            }
        }

    fun relativePathFor(
        mode: StorageMode,
    ): String {
        return when (mode) {
            StorageMode.SHARED_PREFERENCES ->
                "shared_prefs/$SHARED_PREFS_FILE_NAME.xml"

            StorageMode.PLAIN_DATASTORE ->
                "files/datastore/$PLAIN_DATASTORE_FILE_NAME"

            StorageMode.ENCRYPTED_DATASTORE ->
                "files/datastore/$ENCRYPTED_DATASTORE_FILE_NAME"
        }
    }

    private fun createDataStore(
        fileName: String,
        serializer: Serializer<DemoSecret>,
    ): DataStore<DemoSecret> {
        return DataStoreFactory.create(
            serializer = serializer,
            scope = dataStoreScope,
            produceFile = {
                appContext.dataStoreFile(fileName)
            },
        )
    }

    /**
     * The Tink keyset is stored in SharedPreferences,
     * but protected by a master key in Android Keystore.
     */
    private fun createEncryptedSerializer():
            Serializer<DemoSecret> {
        AeadConfig.register()
        val keysetHandle =
            AndroidKeysetManager.Builder()
                .withSharedPref(
                    appContext,
                    TINK_KEYSET_NAME,
                    TINK_KEYSET_PREFS_FILE,
                )
                .withKeyTemplate(
                    KeyTemplate.createFrom(
                        PredefinedAeadParameters.AES256_GCM,
                    ),
                )
                .withMasterKeyUri(
                    "android-keystore://$MASTER_KEY_ALIAS",
                )
                .build()
                .keysetHandle

        val aead = keysetHandle.getPrimitive(
            RegistryConfiguration.get(),
            Aead::class.java,
        )

        return AeadSerializer(
            aead = aead,
            wrappedSerializer = DemoSecretSerializer,

            /**
             * File name used as unique associated data.
             */
            associatedData =
                ENCRYPTED_DATASTORE_FILE_NAME
                    .encodeToByteArray(),
        )
    }

    private fun backingFileFor(
        mode: StorageMode,
    ): File {
        return when (mode) {
            StorageMode.SHARED_PREFERENCES -> {
                File(
                    appContext.applicationInfo.dataDir,
                    "shared_prefs/" +
                            "$SHARED_PREFS_FILE_NAME.xml",
                )
            }

            StorageMode.PLAIN_DATASTORE -> {
                appContext.dataStoreFile(
                    PLAIN_DATASTORE_FILE_NAME,
                )
            }

            StorageMode.ENCRYPTED_DATASTORE -> {
                appContext.dataStoreFile(
                    ENCRYPTED_DATASTORE_FILE_NAME,
                )
            }
        }
    }

    private fun createRawPreview(
        mode: StorageMode,
        bytes: ByteArray,
    ): String {
        return when (mode) {
            StorageMode.SHARED_PREFERENCES -> {
                bytes
                    .toString(Charsets.UTF_8)
                    .replace("\n", " ")
                    .take(MAX_TEXT_PREVIEW)
            }

            StorageMode.PLAIN_DATASTORE,
            StorageMode.ENCRYPTED_DATASTORE -> {
                val ascii = bytes
                    .take(MAX_BINARY_PREVIEW)
                    .joinToString(separator = "") { byte ->
                        val value = byte.toInt() and 0xFF

                        if (value in 32..126) {
                            value.toChar().toString()
                        } else {
                            "."
                        }
                    }

                val hex = bytes
                    .take(MAX_BINARY_PREVIEW)
                    .joinToString(separator = " ") { byte ->
                        "%02X".format(
                            byte.toInt() and 0xFF,
                        )
                    }

                buildString {
                    appendLine("ASCII preview:")
                    appendLine(ascii)
                    appendLine()
                    appendLine("HEX preview:")
                    append(hex)
                }
            }
        }
    }

    private fun ByteArray.containsSequence(
        target: ByteArray,
    ): Boolean {
        if (target.isEmpty()) {
            return true
        }

        if (size < target.size) {
            return false
        }

        val lastStartIndex = size - target.size

        for (startIndex in 0..lastStartIndex) {
            var matches = true

            for (offset in target.indices) {
                if (
                    this[startIndex + offset] !=
                    target[offset]
                ) {
                    matches = false
                    break
                }
            }

            if (matches) {
                return true
            }
        }

        return false
    }

    companion object {
        @Volatile
        private var instance:
                StorageLabRepository? = null

        fun getInstance(
            context: Context,
        ): StorageLabRepository {
            return instance ?: synchronized(this) {
                instance ?: StorageLabRepository(
                    context.applicationContext,
                ).also {
                    instance = it
                }
            }
        }

        private const val SHARED_PREFS_FILE_NAME =
            "insecure_demo"

        private const val PLAIN_DATASTORE_FILE_NAME =
            "plain_secret.bin"

        private const val ENCRYPTED_DATASTORE_FILE_NAME =
            "encrypted_secret.bin"

        private const val KEY_USERNAME =
            "username"

        private const val KEY_REFRESH_TOKEN =
            "refresh_token"

        private const val KEY_ACCOUNT_TIER =
            "account_tier"

        private const val TINK_KEYSET_NAME =
            "secure_storage_lab_keyset"

        private const val TINK_KEYSET_PREFS_FILE =
            "tink_keyset_prefs"

        private const val MASTER_KEY_ALIAS =
            "secure_storage_lab_master_key"

        private const val MAX_TEXT_PREVIEW =
            500

        private const val MAX_BINARY_PREVIEW =
            96
    }
}