package com.nearer.app

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test
import java.security.SecureRandom

class EncryptedBackupArchiveTest {
    private val password = "my-private-recovery-phrase".toCharArray()
    private val payload = """{"version":1,"profile":{"nearerId":"23456789ABCD"},"messages":[]}""".toByteArray()

    @Test fun encryptsAndRestoresOnAnotherDeviceWithoutKeystoreState() {
        val archive = EncryptedBackupArchive.encrypt(payload, password)
        assertFalse(payload.contentEquals(archive))
        assertArrayEquals(payload, EncryptedBackupArchive.decrypt(archive, password))
    }

    @Test fun usesFreshSaltAndIvForEveryBackup() {
        val first = EncryptedBackupArchive.encrypt(payload, password)
        val second = EncryptedBackupArchive.encrypt(payload, password)
        assertFalse(first.contentEquals(second))
    }

    @Test fun rejectsIncorrectPassword() {
        val archive = EncryptedBackupArchive.encrypt(payload, password)
        assertThrows(IllegalArgumentException::class.java) {
            EncryptedBackupArchive.decrypt(archive, "another-recovery-password".toCharArray())
        }
    }

    @Test fun rejectsTamperedHeaderAndCiphertext() {
        val archive = EncryptedBackupArchive.encrypt(payload, password)
        val changed = archive.copyOf().also { it[it.lastIndex] = (it.last().toInt() xor 1).toByte() }
        assertThrows(IllegalArgumentException::class.java) {
            EncryptedBackupArchive.decrypt(changed, password)
        }
        val badMagic = archive.copyOf().also { it[0] = 0 }
        assertThrows(IllegalArgumentException::class.java) {
            EncryptedBackupArchive.decrypt(badMagic, password)
        }
    }

    @Test fun rejectsWeakPasswordsAndInvalidPayloadSizes() {
        assertThrows(IllegalArgumentException::class.java) {
            EncryptedBackupArchive.encrypt(payload, "short".toCharArray())
        }
        assertThrows(IllegalArgumentException::class.java) {
            EncryptedBackupArchive.encrypt(ByteArray(0), password)
        }
        assertThrows(IllegalArgumentException::class.java) {
            EncryptedBackupArchive.decrypt(byteArrayOf(1, 2, 3), password)
        }
    }

    @Test fun rejectsUnsupportedArchiveVersion() {
        val archive = EncryptedBackupArchive.encrypt(payload, password)
        val changed = archive.copyOf().also { it[4] = 2 }
        assertThrows(IllegalArgumentException::class.java) {
            EncryptedBackupArchive.decrypt(changed, password)
        }
    }

    @Test fun deterministicRandomSourceStillProducesValidArchive() {
        val random = object : SecureRandom() {
            private var next = 0
            override fun nextBytes(bytes: ByteArray) {
                bytes.indices.forEach { bytes[it] = (next++).toByte() }
            }
        }
        val archive = EncryptedBackupArchive.encrypt(payload, password, random)
        assertArrayEquals(payload, EncryptedBackupArchive.decrypt(archive, password))
    }
}
