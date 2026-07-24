package com.example.sharedpreferencesdemo.storage

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.Serializer
import com.example.sharedpreferencesdemo.model.DemoSecret
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream


object DemoSecretSerializer : Serializer<DemoSecret> {

    private const val FORMAT_VERSION = 1

    override val defaultValue: DemoSecret =
        DemoSecret.EMPTY

    override suspend fun readFrom(
        input: InputStream,
    ): DemoSecret {
        val dataInput = DataInputStream(input)

        return try {
            val version = dataInput.readInt()

            if (version != FORMAT_VERSION) {
                throw CorruptionException(
                    "Unsupported DemoSecret format version: $version",
                )
            }

            DemoSecret(
                username = dataInput.readUTF(),
                refreshToken = dataInput.readUTF(),
                accountTier = dataInput.readUTF(),
            )
        } catch (exception: IOException) {
            throw CorruptionException(
                "Cannot deserialize DemoSecret.",
                exception,
            )
        }
    }

    override suspend fun writeTo(
        t: DemoSecret,
        output: OutputStream,
    ) {
        val dataOutput = DataOutputStream(output)

        dataOutput.writeInt(FORMAT_VERSION)
        dataOutput.writeUTF(t.username)
        dataOutput.writeUTF(t.refreshToken)
        dataOutput.writeUTF(t.accountTier)
        dataOutput.flush()
    }
}