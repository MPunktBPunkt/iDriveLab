# Experimente

Status: Form ist da, Runner ist nicht da. Replay ist nicht da.

Ein Experiment ist später ein benannter Ablauf, der eine Session erzeugt. Zwei Sessions kann man dann vergleichen. Vergleich und Replay sind Phase 6.

Die Datenklasse `ExperimentPlan` hat:

- `name`
- `setup`: Liste von Schritten, als Text
- `expected`: Liste erwarteter Beobachtungen, als Text
- `status`: in 0.1.0 nur der Platzhalter `NOT_RUN`

Es gibt keine Schrittmaschine und keine Assertion gegen eine echte Head Unit.

Beispiel, das noch niemand ausgeführt hat:

```
name: CDS property
setup:
  new session
  authenticate
  create CDS client
  subscribe
expected:
  property changed events
```

Authentifizieren und Subscriben sind in dieser Version keine Schritte, die die App ausführt. Die erwartete Property und ihr Ident stehen hier nicht, weil sie nicht belegt sind.

## Evidence

Eine Beobachtung für einen späteren technology-audit-Export:

- `observationId`
- `status`
- `claim`
- `sessionId`
- `evidence` (Verweise wie `packet-1`)
- `timestamp`, `reproduction`, `notes`

`EvidenceDocument` schreibt dieses JSON. Die App hat dafür noch keinen Knopf und kein GitHub. Notizen laufen durch die Passwort-Schwärzung, Rohbytes nicht: das Passwort gehört nicht in den Fahrzeugstrom, und die Bytes dürfen nicht verändert werden.

Schwärzung gilt für Geheimnisse ab 8 Zeichen. Kürzere Passwörter lehnt die Einstellung ab.
