# TEMPLATE — iDrive Basic Vollbild / id5-mirror-lab (FS-M)

**Datum:** YYYY-MM-DD  
**APK:** iDrive Basic `versionName` / `versionCode`  
**Profil:** `id5-mirror-lab`  
**Zielmodell:** `raImageModel` **___** @ State **___**  
**Evidenz:** WIRE-MEASURED / HUMAN-OBSERVED / F20-MEASURED

## Checklist

| Schritt | Ergebnis | Beleg |
|---------|----------|-------|
| `rhmi_triggerEvent(6→state)` quittiert | | capture / logcat |
| Event **11** VISIBLE für `stateId` | | `RhmiMirrorObservedSession` |
| `rhmi_setProperty` 9/10/20/21/3 vor `setData` | | wire log |
| `rhmi_setData` IMAGEDATA auf Modell | | byteLength |
| HU größer/sichtbarer als Cover **456** | | **Foto** |

## Fehler

- Schritt (trigger / property / data):
- Exakter Fehlertext (`ServiceException`, `MALFORMED`, …):

## Notizen