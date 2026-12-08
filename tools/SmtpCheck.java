import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * Minimal SMTP probe for the Brevo relay.
 * Prints every server reply so an app-level 503 can be traced to its real cause.
 *
 * Usage:
 *   java tools/SmtpCheck.java
 * Reads MAIL_HOST / MAIL_PORT / MAIL_USERNAME / MAIL_PASSWORD / MAIL_FROM from the environment,
 * or pass them as arguments in that order.
 */
public class SmtpCheck {

    private static BufferedReader reader;
    private static BufferedWriter writer;
    private static String secret = "";

    public static void main(String[] args) throws Exception {
        String host = pick("MAIL_HOST", args, 0, "smtp-relay.brevo.com");
        int port = Integer.parseInt(pick("MAIL_PORT", args, 1, "587"));
        String user = pick("MAIL_USERNAME", args, 2, "");
        String pass = pick("MAIL_PASSWORD", args, 3, "");
        String from = bare(pick("MAIL_FROM", args, 4, ""));
        String to = args.length > 5 ? bare(args[5]) : from;
        secret = pass;

        System.out.println("host=" + host + "  port=" + port);
        System.out.println("user=" + user);
        System.out.println("from=" + from);
        System.out.println("to  =" + to);
        System.out.println("--------------------------------------------------");

        if (user.isEmpty() || pass.isEmpty() || from.isEmpty()) {
            System.out.println("!! MAIL_USERNAME / MAIL_PASSWORD / MAIL_FROM is empty");
            return;
        }
        if (!from.contains("@")) {
            System.out.println("!! MAIL_FROM does not look like an e-mail address");
            return;
        }

        Socket socket;
        try {
            socket = new Socket(host, port);
        } catch (IOException ex) {
            System.out.println("!! cannot reach " + host + ":" + port + " -> " + ex);
            return;
        }
        socket.setSoTimeout(20000);
        reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        writer = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));

        if (!expect(read(), "220")) return;
        if (!expect(cmd("EHLO campus-loop"), "250")) return;
        if (!expect(cmd("STARTTLS"), "220")) return;

        SSLSocket tls = (SSLSocket) ((SSLSocketFactory) SSLSocketFactory.getDefault())
                .createSocket(socket, host, port, true);
        tls.startHandshake();
        reader = new BufferedReader(new InputStreamReader(tls.getInputStream(), StandardCharsets.UTF_8));
        writer = new BufferedWriter(new OutputStreamWriter(tls.getOutputStream(), StandardCharsets.UTF_8));
        System.out.println("[tls] " + tls.getSession().getProtocol() + " handshake ok");

        if (!expect(cmd("EHLO campus-loop"), "250")) return;
        if (!expect(cmd("AUTH LOGIN"), "334")) return;
        if (!expect(cmd(b64(user)), "334")) return;
        if (!expect(cmd(b64(pass)), "235")) {
            System.out.println();
            System.out.println("=> AUTH FAILED.");
            System.out.println("   MAIL_USERNAME must be the SMTP login, e.g. 1234567@smtp-brevo.com");
            System.out.println("   MAIL_PASSWORD must be the SMTP key (xsmtpsib-...), not your Brevo password.");
            return;
        }
        if (!expect(cmd("MAIL FROM:<" + from + ">"), "250")) {
            System.out.println();
            System.out.println("=> SENDER REJECTED.");
            System.out.println("   '" + from + "' is not a verified sender in Brevo.");
            System.out.println("   Verify it under Senders, or fix MAIL_FROM to match the verified address.");
            return;
        }
        if (!expect(cmd("RCPT TO:<" + to + ">"), "250")) return;
        expect(cmd("QUIT"), "221");
        System.out.println();
        System.out.println("=> OK: Brevo accepted the envelope from " + from + " to " + to + ".");
        System.out.println("   If no mail arrives, the problem is delivery (spam folder / DMARC), not SMTP.");
    }

    private static String cmd(String text) throws IOException {
        System.out.println("> " + (text.equals(secret) || text.equals(b64(secret)) ? "***" : text));
        writer.write(text + "\r\n");
        writer.flush();
        return read();
    }

    private static String read() throws IOException {
        StringBuilder all = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) {
            System.out.println("< " + line);
            all.append(line).append('\n');
            if (line.length() < 4 || line.charAt(3) != '-') break;
        }
        return all.toString();
    }

    private static boolean expect(String response, String code) {
        if (response.startsWith(code)) return true;
        System.out.println();
        System.out.println("!! expected " + code + " but the server answered otherwise (see reply above)");
        return false;
    }

    private static String b64(String value) {
        return Base64.getEncoder().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private static String pick(String env, String[] args, int index, String fallback) {
        String value = System.getenv(env);
        if (value != null && !value.isBlank()) return value.trim();
        if (args.length > index && !args[index].isBlank()) return args[index].trim();
        return fallback;
    }

    private static String bare(String value) {
        String text = value == null ? "" : value.trim();
        int open = text.indexOf('<');
        int close = text.indexOf('>');
        if (open >= 0 && close > open) return text.substring(open + 1, close).trim();
        return text;
    }
}
