import java.net.HttpURLConnection;
import java.net.URI;

class Health {
    public static void main(String[] args) throws Exception {
        var connection = (HttpURLConnection) URI.create("http://127.0.0.1:8080/login").toURL().openConnection();
        connection.setConnectTimeout(2000);
        connection.setReadTimeout(3000);
        if (connection.getResponseCode()!=200) System.exit(1);
    }
}
