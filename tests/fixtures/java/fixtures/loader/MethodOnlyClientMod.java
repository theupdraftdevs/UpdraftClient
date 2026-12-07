package fixtures.loader;

// Deliberately has the expected method but does not implement the Fabric API
// interface. A matching method name alone must not make this a valid entrypoint.
public class MethodOnlyClientMod {
    public void onInitializeClient() {
        OrderLog.record("invalid-client");
    }
}
