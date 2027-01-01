package com.dadcar.launcher;

import android.content.Context;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.Socket;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;

/**
 * Bundles official Let's Encrypt root CAs (ISRG Root X1 & ISRG Root X2) alongside
 * Android's system trust store and enforces TLS 1.2 on API 23 (Android 6.0.1),
 * keeping full certificate chain & hostname verification enabled.
 */
public final class TlsHelper {

    private static final String[] CERT_ASSETS = {
            "certs/isrgrootx1.pem",
            "certs/isrg-root-x2.pem"
    };

    private static volatile SSLSocketFactory sFactory;

    private TlsHelper() {
    }

    public static void apply(Context ctx, HttpsURLConnection conn) {
        if (ctx == null || conn == null) return;
        try {
            SSLSocketFactory factory = getSocketFactory(ctx);
            if (factory != null) {
                conn.setSSLSocketFactory(factory);
            }
        } catch (Throwable ignored) {
        }
    }

    private static SSLSocketFactory getSocketFactory(Context ctx) {
        SSLSocketFactory cached = sFactory;
        if (cached != null) return cached;
        synchronized (TlsHelper.class) {
            if (sFactory != null) return sFactory;
            try {
                final X509TrustManager systemTm = findDefaultTrustManager(null);
                final X509TrustManager extraTm = buildBundledTrustManager(ctx.getApplicationContext());
                if (systemTm == null && extraTm == null) {
                    return null;
                }

                X509TrustManager compositeTm = new X509TrustManager() {
                    @Override
                    public void checkClientTrusted(X509Certificate[] chain, String authType)
                            throws CertificateException {
                        if (systemTm != null) {
                            systemTm.checkClientTrusted(chain, authType);
                        } else if (extraTm != null) {
                            extraTm.checkClientTrusted(chain, authType);
                        } else {
                            throw new CertificateException("No trust manager available");
                        }
                    }

                    @Override
                    public void checkServerTrusted(X509Certificate[] chain, String authType)
                            throws CertificateException {
                        if (systemTm != null) {
                            try {
                                systemTm.checkServerTrusted(chain, authType);
                                return;
                            } catch (CertificateException sysErr) {
                                if (extraTm == null) {
                                    throw sysErr;
                                }
                            }
                        }
                        if (extraTm != null) {
                            extraTm.checkServerTrusted(chain, authType);
                            return;
                        }
                        throw new CertificateException("No trust manager available");
                    }

                    @Override
                    public X509Certificate[] getAcceptedIssuers() {
                        List<X509Certificate> out = new ArrayList<X509Certificate>();
                        if (systemTm != null && systemTm.getAcceptedIssuers() != null) {
                            out.addAll(Arrays.asList(systemTm.getAcceptedIssuers()));
                        }
                        if (extraTm != null && extraTm.getAcceptedIssuers() != null) {
                            out.addAll(Arrays.asList(extraTm.getAcceptedIssuers()));
                        }
                        return out.toArray(new X509Certificate[out.size()]);
                    }
                };

                SSLContext sslContext;
                try {
                    sslContext = SSLContext.getInstance("TLSv1.2");
                } catch (Throwable ignored) {
                    sslContext = SSLContext.getInstance("TLS");
                }
                sslContext.init(null, new TrustManager[]{compositeTm}, null);
                sFactory = new Tls12SocketFactory(sslContext.getSocketFactory());
                return sFactory;
            } catch (Throwable ignored) {
                return null;
            }
        }
    }

    private static X509TrustManager buildBundledTrustManager(Context appCtx) {
        try {
            KeyStore ks = KeyStore.getInstance(KeyStore.getDefaultType());
            ks.load(null, null);
            CertificateFactory cf = CertificateFactory.getInstance("X.509");
            int added = 0;
            for (int i = 0; i < CERT_ASSETS.length; i++) {
                InputStream is = null;
                try {
                    is = appCtx.getAssets().open(CERT_ASSETS[i]);
                    Certificate cert = cf.generateCertificate(is);
                    ks.setCertificateEntry("bundled_" + i, cert);
                    added++;
                } catch (Throwable ignored) {
                } finally {
                    try {
                        if (is != null) is.close();
                    } catch (Throwable ignored) {
                    }
                }
            }
            if (added == 0) return null;
            return findDefaultTrustManager(ks);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static X509TrustManager findDefaultTrustManager(KeyStore ks) {
        try {
            TrustManagerFactory tmf = TrustManagerFactory.getInstance(
                    TrustManagerFactory.getDefaultAlgorithm());
            tmf.init(ks);
            TrustManager[] tms = tmf.getTrustManagers();
            if (tms != null) {
                for (int i = 0; i < tms.length; i++) {
                    if (tms[i] instanceof X509TrustManager) {
                        return (X509TrustManager) tms[i];
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static final class Tls12SocketFactory extends SSLSocketFactory {
        private final SSLSocketFactory delegate;

        Tls12SocketFactory(SSLSocketFactory delegate) {
            this.delegate = delegate;
        }

        @Override
        public String[] getDefaultCipherSuites() {
            return delegate.getDefaultCipherSuites();
        }

        @Override
        public String[] getSupportedCipherSuites() {
            return delegate.getSupportedCipherSuites();
        }

        @Override
        public Socket createSocket(Socket s, String host, int port, boolean autoClose) throws IOException {
            return enableTls12(delegate.createSocket(s, host, port, autoClose));
        }

        @Override
        public Socket createSocket(String host, int port) throws IOException {
            return enableTls12(delegate.createSocket(host, port));
        }

        @Override
        public Socket createSocket(String host, int port, InetAddress localHost, int localPort) throws IOException {
            return enableTls12(delegate.createSocket(host, port, localHost, localPort));
        }

        @Override
        public Socket createSocket(InetAddress host, int port) throws IOException {
            return enableTls12(delegate.createSocket(host, port));
        }

        @Override
        public Socket createSocket(InetAddress address, int port, InetAddress localAddress, int localPort) throws IOException {
            return enableTls12(delegate.createSocket(address, port, localAddress, localPort));
        }

        private static Socket enableTls12(Socket socket) {
            if (socket instanceof SSLSocket) {
                SSLSocket ss = (SSLSocket) socket;
                try {
                    ss.setEnabledProtocols(new String[]{"TLSv1.2"});
                } catch (Throwable ignored) {
                }
            }
            return socket;
        }
    }
}
