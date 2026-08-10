# EppClient Lib for NIC.KZ

[![CI](https://github.com/B1t1ng/epp-client-nic/actions/workflows/ci.yml/badge.svg)](https://github.com/B1t1ng/epp-client-nic/actions/workflows/ci.yml)

`EppClient Lib` is one Java 25 Maven project: a reusable blocking EPP library and a command-line program that demonstrates it. The current MVP establishes a TCP/TLS EPP session and implements two NIC.KZ contact operations:

- `contact:create` — creates a contact and optionally sends `contact-ext 1.0` residence details.
- `contact:update` — changes only telephone, fax, e-mail, and contact password (`authInfo`).

The project deliberately does not yet generate CMS/CAdES-T signatures or implement domain, host, and other EPP commands.

Full architecture and API reference: [docs/PROJECT_DOCUMENTATION.md](docs/PROJECT_DOCUMENTATION.md).

## Requirements

- JDK 25 exactly (`java -version` and `javac -version`);
- Apache Maven 3.9+ (`mvn -version`);
- Git;
- Apache NetBeans 29 for IDE use.

`JAVA_HOME` must point to JDK 25 and `%JAVA_HOME%\bin` must be in `PATH`.

Check the environment in PowerShell:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\verify-environment.ps1
```

## Build and test

Run from the project root:

```powershell
mvn clean verify
```

The single executable/library JAR is created at:

```text
target/epp-client-lib-0.2.0-SNAPSHOT.jar
```

Show CLI help:

```powershell
java -jar .\target\epp-client-lib-0.2.0-SNAPSHOT.jar --help
```

## Run in NetBeans 29

1. Choose **File → Open Project** and select the folder containing this `pom.xml`.
2. Open the root Maven project, not a subfolder from an older copy.
3. Run **Clean and Build** once.
4. Click **Run Project**. It runs the safe `--help` demonstration configured in `nbactions.xml`.
5. To call a NIC.KZ server, use the terminal commands below. They need your real local configuration and environment variables.

## Configure a server connection

Copy the example and change only the non-secret connection values:

```powershell
Copy-Item .\examples\config\epp.properties.example .\examples\config\epp.properties
```

`examples/config/epp.properties` is ignored by Git. It contains names of environment variables, never the secret values themselves.

| Property | Meaning |
| --- | --- |
| `epp.host` | NIC.KZ EPP server name or IP address |
| `epp.port` | EPP port, normally `700` unless NIC.KZ supplies another |
| `epp.tls` | `true` for TLS, `false` only for a local test server |
| `epp.clientId` | Registrar login / client ID |
| `epp.passwordEnv` | Name of the environment variable containing the EPP password |
| `epp.trustStore` | Optional relative or absolute PKCS#12/JKS truststore path |
| `epp.trustStorePasswordEnv` | Environment variable name for the truststore password |
| `epp.keyStore` | Optional client-certificate keystore path |
| `epp.keyStorePasswordEnv` | Environment variable name for the client keystore password |

Set the actual passwords only for the current PowerShell process:

```powershell
$env:EPP_PASSWORD = 'your-epp-password'
$env:EPP_CONTACT_AUTH_INFO = 'contact-transfer-password'
$env:EPP_NEW_CONTACT_AUTH_INFO = 'new-contact-transfer-password'
```

The client has no trust-all mode. TLS validates the certificate chain and host name.

## Create a contact

Copy and adapt the request example:

```powershell
Copy-Item .\examples\requests\contact-create.properties.example .\examples\requests\contact-create.properties
```

For a Kazakhstan resident, set the `contact.residence.*` values. The implementation validates a Kazakhstan BIN/IIN as exactly 12 digits. For `contact.int.*`, textual fields must be Latin or transliterated; use `contact.loc.*` for the local Cyrillic address.

Run the command:

```powershell
java -jar .\target\epp-client-lib-0.2.0-SNAPSHOT.jar contact-create `
  --config .\examples\config\epp.properties `
  --request .\examples\requests\contact-create.properties
```

The CLI performs this session automatically:

```text
TCP/TLS connect → server greeting → login → contact:create → logout → close
```

It prints a readable greeting and every EPP response, including result code/message and transaction IDs. An EPP error response returns process exit code `3`; local configuration or validation errors return `2`.

## Update a contact

Copy the request example:

```powershell
Copy-Item .\examples\requests\contact-update.properties.example .\examples\requests\contact-update.properties
```

Then run:

```powershell
java -jar .\target\epp-client-lib-0.2.0-SNAPSHOT.jar contact-update `
  --config .\examples\config\epp.properties `
  --request .\examples\requests\contact-update.properties
```

This MVP intentionally does not update name, organisation, postal address, or residence details. NIC.KZ rules prevent changes to registrant identity data after a contact becomes a domain registrant; keeping the first update command limited to communication fields avoids creating an unsafe or misleading workflow.

## XML tools

The library also contains two local tools that do not connect to a server:

```powershell
java -jar .\target\epp-client-lib-0.2.0-SNAPSHOT.jar parse `
  --input .\examples\responses\response-success.xml

java -jar .\target\epp-client-lib-0.2.0-SNAPSHOT.jar render `
  --template .\request-template.xml `
  --var domain=example.kz
```

`render` replaces scalar `${name}` variables only in XML text nodes and attributes. It XML-escapes values and reports a missing variable or malformed XML. It intentionally has no loops or conditions.

## Library use

The CLI uses the same public library API that another Java application can use:

```java
try (EppProfile profile = EppProfileLoader.load(Path.of("epp.properties"));
     EppClient client = EppClient.connect(profile.connectionOptions())) {
    EppMessage greeting = client.greeting();
    EppMessage login = client.login(profile.credentials(), "LOGIN-1");
    EppMessage result = client.createContact(createRequest);
    client.logout("LOGOUT-1");
}
```

One `EppClient` session sends one request at a time. Use a separate client/session when future work needs concurrency.

## Standards

The transport follows [RFC 3734](https://www.rfc-editor.org/rfc/rfc3734.html). The contact workflow follows the [NIC.KZ EPP standards archive](https://nic.kz/archive/epp-standarts.jsp) and the published [contact validation rules](https://www.nic.kz/archive/appendix-1-contact-validation-and-structure-changes_kk.txt8).

Do not commit server addresses, account IDs, passwords, certificates, private keys, or real customer EPP XML.
