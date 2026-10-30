# KazNIC EPP Client

Java 25 EPP client with core, KazNIC profile, RDAP, console and local Vaadin desktop modules.

For Windows, download the Windows x64 release archive, extract it completely and run `KazNIC-EPP.exe`. Java is included. The archive contains a copy of the project's `private-input` with the working test accounts and profiles.

The console archive includes the console JAR and its `lib` directory. Run `java -jar epp-client-console-0.1.3.jar` with Java 25 from the extracted directory.

Build all modules with `mvn verify`. Build the Windows application with `mvn -Pwindows-package verify` on Windows with JDK 25.

See [desktop instructions](epp-client-web/README.md) and [documentation](docs/).
