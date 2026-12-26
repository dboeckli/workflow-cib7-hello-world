package ch.bpm.workflow.example.util;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.containers.ComposeContainer;

import java.io.File;
import java.util.Locale;

public final class ComposeTestSupport {

    public static final String LDAP_SERVICE = "ldap";

    public static final int LDAP_PORT = 389;

    public static final String APIFIRST_SERVICE = "apifirst-server-jpa";

    public static final int APIFIRST_PORT = 8082;

    private static final String PROJECT_NAME = "workflow-cib7-hello-world";

    private ComposeTestSupport() {
    }

    public static ComposeContainer composeContainer(Class<?> testClass) {
        return new ComposeContainer(projectName(testClass), new File("compose.yaml"));
    }

    public static String projectName(Class<?> testClass) {
        String className = testClass.getSimpleName().replaceAll("([a-z0-9])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT);
        return PROJECT_NAME + "-" + className;
    }

    public static String ldapUrl(ComposeContainer composeContainer) {
        return "ldap://" + composeContainer.getServiceHost(LDAP_SERVICE, LDAP_PORT) + ":"
                + composeContainer.getServicePort(LDAP_SERVICE, LDAP_PORT);
    }

    public static void registerLdapProperties(DynamicPropertyRegistry registry, ComposeContainer composeContainer) {
        registry.add("spring.ldap.url", () -> ldapUrl(composeContainer));
        registry.add("camunda-ldap-plugin.url", () -> ldapUrl(composeContainer));
    }

    public static void registerApifirstProperties(DynamicPropertyRegistry registry, ComposeContainer composeContainer) {
        registry.add("application.apifirst-server-jpa.host",
                () -> composeContainer.getServiceHost(APIFIRST_SERVICE, APIFIRST_PORT));
        registry.add("application.apifirst-server-jpa.port",
                () -> String.valueOf(composeContainer.getServicePort(APIFIRST_SERVICE, APIFIRST_PORT)));
    }

}
