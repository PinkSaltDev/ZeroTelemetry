/** A "game" started without any agent: it waits to be attached to, then asks for telemetry. */
public class FakeGame {
    public static void main(String[] args) throws Exception {
        for (int i = 0; i < 300 && System.getProperty("zerotelemetry.active") == null; i++) Thread.sleep(50);
        if (args.length > 2) { // load the telemetry class before the agent arrives
            new com.mojang.authlib.yggdrasil.YggdrasilUserApiService();
        }
        Thread.sleep(1500);
        System.out.println("RESULT " + new com.mojang.authlib.yggdrasil.YggdrasilUserApiService().newTelemetrySession(null).send());
    }
}
