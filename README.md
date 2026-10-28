# KazNIC EPP Client

Java 25 EPP client with core, KazNIC profile, RDAP, console and local Vaadin desktop modules.

For Windows, download the Windows x64 release archive, extract it completely and run `KazNIC-EPP.exe`. Java is included. Create your account file in `private-input` using the supplied example. Keep credentials outside Git.

The console archive includes the console JAR and its `lib` directory. Run `java -jar epp-client-console-0.1.3.jar` with Java 25 from the extracted directory.

Build all modules with `mvn verify`. Build the Windows application with `mvn -Pwindows-package verify` on Windows with JDK 25.

See [desktop instructions](epp-client-web/README.md) and [documented XML](documented-xml/README.md).
