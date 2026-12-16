import Foundation
#if canImport(CryptoKit)
import CryptoKit
#endif

/// Six-digit short-authentication string shared with Android Nearby pairing.
/// It is derived from the authenticated, canonical v3 handshake transcript.
public enum NeaRerPeerVerificationCodeV1 {
    public static func fromTranscript(_ transcript: Data) throws -> String {
        guard !transcript.isEmpty else { throw NeaRerWireError.invalidField("empty verification transcript") }
        #if canImport(CryptoKit)
        let digest = Array(SHA256.hash(data: transcript))
        let b0 = UInt32(digest[0])
        let b1 = UInt32(digest[1])
        let b2 = UInt32(digest[2])
        let b3 = UInt32(digest[3])
        let value = (b0 << 24) | (b1 << 16) | (b2 << 8) | b3
        let code = String(value % 1_000_000)
        return String(repeating: "0", count: 6 - code.count) + code
        #else
        throw NeaRerWireError.invalidPublicKey
        #endif
    }
}
