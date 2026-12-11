# Protokoll

Was der Code in 0.1.0 wirklich auswertet. Quelle der Formen ist iDriveSim, vor allem `docs/BT-PARAMETERS.md`, `docs/protocol-boundaries.md` und die dort beschriebenen BCL-/Etch-Regeln. In diesem Repository ist das `SIMULATOR`, bis eine Session auf dem Telefon dieselben Bytes zeigt.

## BCL

Header, 8 Byte, big-endian: `command u16`, `src u16`, `dest u16`, `length u16`, dann `length` Payload-Bytes.

| Wert | Bedeutung | Beleg |
| --- | --- | --- |
| `12 34 56 78` | INIT. Das sind vier Bytes, nicht der ASCII-Text `12345678` | SIMULATOR |
| Befehle 1..12 | OPEN, DATA, CLOSE, HANDSHAKE, SELECT_PROTO, DATA_ACK, ACK, KNOCK, LAUNCH, HANGUP, BROADCAST, REGISTER | SIMULATOR, Desk-Enum |
| Ziel 4004 | Etch | SIMULATOR |
| Ziel 5001 | Watchdog | SIMULATOR |
| Handshake-Payload | `version u16`, `instanceId u16`, `bufferSize u32` | SIMULATOR |
| Referenz F20 | Version 5, Instanz 14, Puffer `0x4000` | SIMULATOR. Ein Treffer heißt nur, dass diese drei Zahlen passen |
| DATAACK | 4 Byte big-endian, von iDriveSim als `8 + payload_len` beschrieben | SIMULATOR |
| Watchdog-Ping | `13 37 13 37` | SIMULATOR |
| Knock | 56 Byte, beginnt mit `DEADBEEF DEAD`, enthält die in iDriveSim genannte UUID und den Trailer `DEADBEEF BEEF` | SIMULATOR. Anderer `DEADBEEF`-Präfix wird nicht als BCL-Header gelesen und bleibt im Puffer |

Unbekannte Befehlsnummern werden als Rahmen behalten. Eine Länge über `0x4000` stoppt den Parser und verwirft den Puffer nicht. `0x4000` ist der dokumentierte Handshake-Puffer, keine gemessene Obergrenze jeder PDU.

Eine Bluetooth-Lesung ist kein Rahmen. Der Decoder puffert.

SELECT_PROTO hat hier keine weitere Deutung. Die Payload bleibt roh.

## Etch

Umschlag: `DEADBEEF`, dann `u32` big-endian Körperlänge, dann der Körper. Ein DATA-Rahmen auf Port 4004 (Quelle oder Ziel) wird in diesen Umschlag gelegt. Eine Nachricht darf über mehrere DATA-Rahmen und mehrere Lesungen gehen.

Typenhash, wenn der Körper mit Version `0x03` und `TC_INT` (`0x86`) beginnt: die nächsten 4 Byte. Sonst `knownHash=false`.

Der Name ist `de.bmw.idrive.BMWRemoting.<kurzname>`, gehasht mit SDBM, Startwert 5381:

`h = byte + (h << 6) + (h << 16) - h`

Diese sechs Hashes stehen in iDriveSim `BT-PARAMETERS.md` und werden vom Test geprüft:

| Name | Hash |
| --- | --- |
| `sas_certificate` | `0x304ba8bb` |
| `_result_sas_certificate` | `0x9c6372b8` |
| `sas_login` | `0x7e002a4d` |
| `_result_sas_login` | `0xa6b0ffca` |
| `rhmi_getCapabilities` | `0x06688121` |
| `_result_rhmi_getCapabilities` | `0x19481364` |

Weitere Namen in `EtchMethods` sind eine Erkennungsliste aus iDriveSim und dem Forschungsauftrag, keine Beobachtungsliste. `rhmi_onHmiEvent` ist dort benannt. Sein Hash ist gerechnet, nicht aus einem Mitschnitt kopiert.

`knownFraming`, `knownHash` und `knownMethod` bleiben getrennt. Ein unbekannter Hash wird nicht verworfen.

## String-Map

`EtchStringMap` bildet die Form nach, die iDriveSim `EncodeStringMap` als F20-`_Etch_Map` beschreibt: `TC_CUSTOM`, Typ `_Etch_Map`, ein Feld `keysAndValues`, dann ein Array aus abwechselnden Strings. Passt die Form nicht, ist das Ergebnis `null`. Die Rohbytes bleiben.

Zahlen: Werte von -64 bis 127 sind ein einzelnes Byte, weil die Typcodes `0x80..0xBF` belegen. Das entspricht dem Kommentar in iDriveSim über das Telefon. Der iDriveSim-Encoder schreibt Längen 32..127 dagegen als `TC_BYTE`. Dieser Decoder akzeptiert beide Formen. Welche Form die F20 für eine konkrete Map sendet, ist hier `UNVERIFIED`.

Die Capability-Map wird in 0.1.0 nicht ausgepackt. `capabilities.json` bleibt `UNKNOWN` und leer.

## Menü und Register

Ab 0.3.0 baut die App `sas_certificate` und `sas_login`; die Signatur kommt vom myBMW-Security-Modul auf dem Telefon, nicht aus diesem Repository.

`MenuCalls` schreibt BCL-DATA auf Ziel 4004, Quelle 10. Die Etch-Felder folgen `EtchSdbm` und der Feldreihenfolge im Laborprofil `bt_host_fake_phone.py`:

| Aufruf | Felder |
| --- | --- |
| `am_create` | `_messageId` |
| `am_registerApp` | `_messageId`, `handle`, `id`, `name`, `category`, `appId`, `appName` |
| `rhmi_setData` | `_messageId`, `handle` 23, `modelId` 444–447, `value` |
| `cds_create` | `_messageId` |
| `cds_getPropertyAsync` | `_messageId`, `handle`, `propertyName` |

Handle 23 und die Modelle 444–447 sind die Musik-Spine aus dem B3-Feldmitschnitt. Sie sind hier `SIMULATOR` bzw. Feldbeleg einer anderen App. Eine eigene RHMI-Beschreibung wird nicht gesendet. `_messageId` ist immer ein 8-Byte-Long.

Die Registrierung und die Leseaufrufe warten auf den `result`-Handle von `_result_am_create` bzw. `_result_cds_create`. Ein fehlender Handle wird nicht durch eine geratene Zahl ersetzt.

## Nicht implementiert

SAS-Signatur, Zertifikate, Capabilities-Katalog, RHMI-Beschreibung, HMI-Replay. Keine dieser Lücken wird mit erfundenen Feldern gefüllt.
