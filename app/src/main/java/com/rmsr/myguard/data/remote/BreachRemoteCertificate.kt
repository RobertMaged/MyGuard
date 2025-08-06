package com.rmsr.myguard.data.remote

import android.annotation.SuppressLint
import okhttp3.CipherSuite
import okhttp3.ConnectionSpec
import okhttp3.OkHttpClient
import okhttp3.TlsVersion
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.Base64
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager


internal fun OkHttpClient.Builder.secureWithCertificatePinning(
    fire: IFire
): OkHttpClient.Builder {

    val trustManager = PinningTrustManager { fire.pinners }
    val sslContext = SSLContext.getInstance("TLS")
    sslContext.init(null, arrayOf<TrustManager>(trustManager), SecureRandom())


    val spec = ConnectionSpec.Builder(ConnectionSpec.Companion.MODERN_TLS)
        .tlsVersions(TlsVersion.TLS_1_3, TlsVersion.TLS_1_2)
        .cipherSuites(
//                    TLS 1.3
            CipherSuite.Companion.TLS_CHACHA20_POLY1305_SHA256,
            CipherSuite.Companion.TLS_AES_128_GCM_SHA256,
            CipherSuite.Companion.TLS_AES_256_GCM_SHA384,
//                    TLS 1.2
            CipherSuite.Companion.TLS_ECDHE_ECDSA_WITH_CHACHA20_POLY1305_SHA256,
            CipherSuite.Companion.TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256,
            CipherSuite.Companion.TLS_ECDHE_ECDSA_WITH_AES_256_GCM_SHA384,
            CipherSuite.Companion.TLS_ECDHE_RSA_WITH_AES_128_GCM_SHA256,
            CipherSuite.Companion.TLS_DHE_RSA_WITH_AES_128_GCM_SHA256
        )
        .build()

    return this
        .connectionSpecs(listOf(spec))
        .sslSocketFactory(sslContext.socketFactory, trustManager)
}


@SuppressLint("CustomX509TrustManager")
private class PinningTrustManager(
    val validPins: () -> Array<String>
) : X509TrustManager {

    override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
        if (chain.isNullOrEmpty())
            throw CertificateException("Empty certificate chain")

        val cert = chain[0]
        val publicKey = cert.publicKey.encoded

        val sha256 = MessageDigest.getInstance("SHA-256").digest(publicKey)
        val base64Pin = "sha256/" + Base64.getEncoder().encodeToString(sha256)

        if (base64Pin !in validPins())
            throw CertificateException("Certificate pin mismatch for haveibeenpwned")

    }

    override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) =
        Unit

    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
}