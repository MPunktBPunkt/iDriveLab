# CDS — Property-Referenz (Kit / AAIdrive / iDriveLab)

Automatisch generiert aus Kit-IDs und [F20-Referenzfahrten](examples/reference-sessions/README.md) sowie optional `--inbox` (F20 `vehicle-bmw`, `headUnit.evidence=OBSERVED`). **264** Properties (ohne `vehicle.VIN`), **44** in AAIdrive „Fahrzeuginformationen“, **181** mit RESPONSE, **83** noch **OPEN**.

**VALUE: 110** · **ERROR: 36** · **SENTINEL: 33** · **EMPTY: 2**

Letzte RESPONSE je Property nach UTC und Sequenz. Beiträge: **session-20261216-075256** (1 RESPONSE-Namen) · **session-20261216-080626** (13 RESPONSE-Namen) · **session-20261217-074424** (167 RESPONSE-Namen). Quelle ist das beobachtete Fahrzeugprofil der Session, nicht das teilweise widersprüchliche `evidence` des Decoders.

ERROR = Fehlerobjekt (auch verschachtelt), EMPTY = leer/null, SENTINEL = möglicher Platzhalter (-1, 255 oder leere Liste/Objekt, auch in Teilfeldern). Das ist eine Heuristik: z. B. kann −1 °C richtig sein. VALUE ist keine Plausibilitätsgarantie. OPEN bedeutet keine beobachtete RESPONSE, nicht fehlende Unterstützung. Positionen, Freitext und weitere sensible Beispiele sind redigiert.

## Abruf (identisch AAIdrive)

Nach SAS und `cds_create` (Handle aus `_result_cds_create`):

1. `cds_addPropertyChangedEventHandler(handle, ident, propertyName, intervalLimit)`
2. `cds_getPropertyAsync(handle, ident, propertyName)`

Etch-Namen gehasht in `:protocol` (`MenuCalls`). Idents unten als String wie am Wire.

Details: [DEVELOPER-CDS.md](DEVELOPER-CDS.md) · Labor-Probe: `probe-f20-lab.json` lädt diesen Katalog.

AAIdrive-Referenz-UI: Screenshots in iDriveSim `Pictures/aaidrive-*.jpg`.

Katalog-JSON: [examples/cds-property-catalog.json](examples/cds-property-catalog.json).

Regenerieren: `python3 scripts/sync-cds-catalog-from-kit.py`
Optional `--kit PFAD/CDSProperty.kt` für neue IDs und `--inbox PFAD` für zusätzliche beobachtete BMW-Sessions (nur F20 auswählen). Ohne Kit bleiben die Katalog-IDs erhalten.

## Matrix

| propertyName (CDS key) | ident | AAIdrive UI | F20-Wertklasse | Beispiel | Quelle |
|---|---:|:---:|---|---|---|
| `api.carcloud` | 118 |  | ERROR | `{"error":400}` | session-20261217-074424 |
| `api.startJSApp` | 119 |  | VALUE | `[redigiert]` | session-20261216-080626 |
| `atm.atmSettings` | 688 |  | OPEN | — | — |
| `cds.apiRegistry` | 117 |  | OPEN | — | — |
| `climate.ACCompressor` | 1 | ja | VALUE | `{"ACCompressor":1}` | session-20261217-074424 |
| `climate.ACMode` | 3 | ja | VALUE | `{"ACMode":{"maxCool":0,"recirculation":0,"defrost":0}}` | session-20261217-074424 |
| `climate.ACSystemTemperatures` | 4 | ja | VALUE | `{"ACSystemTemperatures":{"evaporator":2,"heatExchanger":11}}` | session-20261217-074424 |
| `climate.airConditionerCompressor` | 97 | ja | SENTINEL | `{"airConditionerCompressor":{"actualPower":255,"dualMode":3,"actualTorque":255}}` | session-20261217-074424 |
| `climate.armRestHeating` | 512 |  | OPEN | — | — |
| `climate.driverSettings` | 5 |  | VALUE | `{"driverSettings":{"desiredTemperature":22.0,"program":3,"automaticBlower":0}}` | session-20261217-074424 |
| `climate.fondSettings` | 506 |  | OPEN | — | — |
| `climate.passengerSettings` | 6 |  | VALUE | `{"passengerSettings":{"desiredTemperature":22.0,"program":63,"automaticBlower…` | session-20261217-074424 |
| `climate.residualHeat` | 7 |  | VALUE | `{"residualHeat":3}` | session-20261217-074424 |
| `climate.seatAutoClimateDR` | 508 |  | OPEN | — | — |
| `climate.seatAutoClimateDRR` | 510 |  | OPEN | — | — |
| `climate.seatAutoClimatePS` | 509 |  | OPEN | — | — |
| `climate.seatAutoClimatePSR` | 511 |  | OPEN | — | — |
| `climate.seatClimate` | 502 |  | OPEN | — | — |
| `climate.seatClimateDRR` | 504 |  | OPEN | — | — |
| `climate.seatClimatePSR` | 505 |  | OPEN | — | — |
| `climate.seatClimatePassenger` | 503 |  | OPEN | — | — |
| `climate.seatHeatDRR` | 500 |  | OPEN | — | — |
| `climate.seatHeatDriver` | 8 |  | VALUE | `{"seatHeatDriver":0}` | session-20261217-074424 |
| `climate.seatHeatPSR` | 501 |  | OPEN | — | — |
| `climate.seatHeatPassenger` | 9 |  | VALUE | `{"seatHeatPassenger":0}` | session-20261217-074424 |
| `climate.ventilation` | 507 |  | OPEN | — | — |
| `comfort.ambientColour` | 530 |  | OPEN | — | — |
| `comfort.ambientLight` | 529 |  | OPEN | — | — |
| `comfort.bodyTraining` | 531 |  | ERROR | `{"error":401}` | session-20261217-074424 |
| `comfort.bodyTrainingStatus` | 532 |  | ERROR | `{"error":401}` | session-20261217-074424 |
| `comfort.scentGenerator` | 528 |  | OPEN | — | — |
| `comfort.seatControlDRR` | 522 |  | OPEN | — | — |
| `comfort.seatControlPS` | 521 |  | OPEN | — | — |
| `comfort.seatControlPSR` | 523 |  | OPEN | — | — |
| `comfort.seatControlRR` | 525 |  | ERROR | `{"error":400}` | session-20261217-074424 |
| `comfort.seatLumbarRL` | 526 |  | OPEN | — | — |
| `comfort.seatLumbarRR` | 527 |  | OPEN | — | — |
| `comfort.seatMassageRL` | 524 |  | OPEN | — | — |
| `comfort.seatMemory` | 533 |  | OPEN | — | — |
| `communication.atmId` | 558 |  | VALUE | `[redigiert]` | session-20261217-074424 |
| `communication.call` | 545 |  | OPEN | — | — |
| `communication.callAvailability` | 555 |  | OPEN | — | — |
| `communication.callDuration0` | 551 |  | OPEN | — | — |
| `communication.callDuration1` | 552 |  | OPEN | — | — |
| `communication.callInfo0` | 553 |  | OPEN | — | — |
| `communication.callInfo1` | 554 |  | OPEN | — | — |
| `communication.callStatus0` | 547 |  | OPEN | — | — |
| `communication.callStatus1` | 548 |  | VALUE | `[redigiert]` | session-20261216-080626 |
| `communication.contactDetail` | 541 |  | SENTINEL | `[redigiert]` | session-20261217-074424 |
| `communication.contactList` | 540 |  | VALUE | `[redigiert]` | session-20261216-080626 |
| `communication.contactPicture` | 542 |  | OPEN | — | — |
| `communication.contactServiceProvider` | 543 |  | OPEN | — | — |
| `communication.controlCall` | 544 |  | OPEN | — | — |
| `communication.controlPhone` | 549 |  | OPEN | — | — |
| `communication.currentCallInfo` | 10 |  | VALUE | `[redigiert]` | session-20261217-074424 |
| `communication.gsmSIAStatus` | 556 |  | VALUE | `[redigiert]` | session-20261217-074424 |
| `communication.infoPlus` | 557 |  | OPEN | — | — |
| `communication.lastCallInfo` | 11 |  | VALUE | `[redigiert]` | session-20261217-074424 |
| `communication.phone` | 550 |  | OPEN | — | — |
| `communication.phoneStatus` | 546 |  | VALUE | `[redigiert]` | session-20261216-080626 |
| `controls.convertibleTop` | 12 |  | ERROR | `{"error":401}` | session-20261217-074424 |
| `controls.cruiseControl` | 13 |  | VALUE | `{"cruiseControl":{"desiredSpeed":30,"status":0}}` | session-20261217-074424 |
| `controls.defrostRear` | 15 |  | VALUE | `{"defrostRear":0}` | session-20261217-074424 |
| `controls.headlights` | 16 | ja | VALUE | `{"headlights":0}` | session-20261217-074424 |
| `controls.lights` | 18 | ja | VALUE | `{"lights":{"brights":0,"parking":0,"frontFog":0,"rearFog":0}}` | session-20261217-074424 |
| `controls.shadowingRoof` | 582 |  | OPEN | — | — |
| `controls.startStopLEDs` | 98 |  | VALUE | `{"startStopLEDs":1}` | session-20261217-074424 |
| `controls.startStopStatus` | 20 |  | VALUE | `{"startStopStatus":130}` | session-20261217-074424 |
| `controls.sunblind` | 583 |  | OPEN | — | — |
| `controls.sunroof` | 21 | ja | SENTINEL | `[redigiert]` | session-20261217-074424 |
| `controls.sunroof2` | 580 |  | OPEN | — | — |
| `controls.tcProxy` | 581 |  | VALUE | `[redigiert]` | session-20261216-080626 |
| `controls.turnSignal` | 22 |  | VALUE | `{"turnSignal":0}` | session-20261217-074424 |
| `controls.windowDriverFront` | 23 | ja | VALUE | `[redigiert]` | session-20261217-074424 |
| `controls.windowDriverRear` | 24 | ja | VALUE | `[redigiert]` | session-20261217-074424 |
| `controls.windowPassengerFront` | 25 | ja | VALUE | `[redigiert]` | session-20261217-074424 |
| `controls.windowPassengerRear` | 26 | ja | VALUE | `[redigiert]` | session-20261217-074424 |
| `controls.windshieldWiper` | 27 |  | VALUE | `{"windshieldWiper":1}` | session-20261217-074424 |
| `driving.DSCActive` | 35 |  | OPEN | — | — |
| `driving.FDRControl` | 100 |  | VALUE | `{"FDRControl":512}` | session-20261217-074424 |
| `driving.SOCHoldState` | 90 |  | ERROR | `{"error":400}` | session-20261217-074424 |
| `driving.acceleration` | 28 |  | VALUE | `{"acceleration":{"lateral":-0.93,"longitudinal":65535.0}}` | session-20261217-074424 |
| `driving.acceleratorPedal` | 29 |  | VALUE | `[redigiert]` | session-20261217-074424 |
| `driving.averageConsumption` | 30 | ja | VALUE | `{"averageConsumption":{"averageConsumption1":5.9,"averageConsumption2":9.2,"u…` | session-20261217-074424 |
| `driving.averageSpeed` | 31 | ja | VALUE | `{"averageSpeed":{"averageSpeed1":52.8,"averageSpeed2":28.0,"unit":1}}` | session-20261217-074424 |
| `driving.brakeContact` | 32 |  | VALUE | `{"brakeContact":0}` | session-20261217-074424 |
| `driving.clutchPedal` | 34 |  | VALUE | `[redigiert]` | session-20261217-074424 |
| `driving.displayRangeElectricVehicle` | 92 | ja | OPEN | — | — |
| `driving.drivingStyle` | 110 | ja | VALUE | `{"drivingStyle":{"accelerate":0.0,"brake":0.0,"shift":0.0}}` | session-20261217-074424 |
| `driving.ecoRange` | 99 |  | VALUE | `{"ecoRange":815}` | session-20261217-074424 |
| `driving.ecoRangeWon` | 96 | ja | VALUE | `{"ecoRangeWon":0.0}` | session-20261217-074424 |
| `driving.ecoTip` | 36 |  | OPEN | — | — |
| `driving.electricalPowerDistribution` | 91 |  | OPEN | — | — |
| `driving.envLearning` | 606 |  | ERROR | `{"error":401}` | session-20261217-074424 |
| `driving.gear` | 37 | ja | VALUE | `{"gear":0}` | session-20261217-074424 |
| `driving.keyNumber` | 101 |  | VALUE | `{"keyNumber":1}` | session-20261217-074424 |
| `driving.keyPosition` | 38 |  | VALUE | `[redigiert]` | session-20261217-074424 |
| `driving.laneBoundaries` | 603 |  | SENTINEL | `{"laneBoundaries":{}}` | session-20261217-074424 |
| `driving.laneBoundariesLoFrq` | 602 |  | SENTINEL | `{"laneBoundariesFrontLowFrq":{}}` | session-20261217-074424 |
| `driving.laneChange` | 604 |  | SENTINEL | `{"laneChange":{}}` | session-20261217-074424 |
| `driving.mode` | 45 | ja | VALUE | `{"mode":3}` | session-20261216-080626 |
| `driving.mode35up` | 590 |  | ERROR | `{"error":401}` | session-20261217-074424 |
| `driving.odometer` | 39 | ja | VALUE | `[redigiert]` | session-20261217-074424 |
| `driving.orInfo` | 598 |  | VALUE | `{"orInfo":15}` | session-20261217-074424 |
| `driving.orNPITextMessage` | 597 |  | VALUE | `{"orNPITextMessage":7}` | session-20261217-074424 |
| `driving.parkingBrake` | 40 | ja | VALUE | `{"parkingBrake":1}` | session-20261217-074424 |
| `driving.rsConfigStatus` | 596 |  | VALUE | `{"rsConfigStatus":{"CountryCodingSpeedSigns":15,"UnitSpeedLimit":3}}` | session-20261217-074424 |
| `driving.shiftIndicator` | 41 |  | VALUE | `{"shiftIndicator":2}` | session-20261217-074424 |
| `driving.signRecognitionFrontCamera` | 605 |  | EMPTY | — | session-20261217-074424 |
| `driving.sliActualSpeedLimitInfo` | 601 |  | SENTINEL | `{"sliActualSpeedLimitInfo":{"actualClearingSpeedLimit":3,"actualSpeedLimit":2…` | session-20261217-074424 |
| `driving.sliNextSpeedLimitRecognition` | 600 |  | SENTINEL | `{"sliNextSpeedLimitRecognition":{"nextClearingSpeedLimit":3,"nextSpeedLimit":…` | session-20261217-074424 |
| `driving.sliTextMessage` | 599 |  | VALUE | `{"sliTextMessage":7}` | session-20261217-074424 |
| `driving.speedActual` | 42 | ja | VALUE | `{"speedActual":76}` | session-20261217-074424 |
| `driving.speedDisplayed` | 43 | ja | OPEN | — | — |
| `driving.steeringWheel` | 44 |  | ERROR | `{"steeringWheel":{"angle":-26.6,"speed":22.9,"error":0}}` | session-20261217-074424 |
| `driving.trafficSignInfo1` | 591 |  | VALUE | `[redigiert]` | session-20261217-074424 |
| `driving.trafficSignInfo2` | 592 |  | VALUE | `[redigiert]` | session-20261217-074424 |
| `driving.trafficSignInfo3` | 593 |  | VALUE | `[redigiert]` | session-20261217-074424 |
| `driving.trafficSignInfo4` | 594 |  | VALUE | `[redigiert]` | session-20261217-074424 |
| `driving.trafficSignInfoVisibility` | 595 |  | VALUE | `{"trafficSignInfoVisibility":3}` | session-20261217-074424 |
| `engine.RPMSpeed` | 50 | ja | VALUE | `{"RPMSpeed":1634}` | session-20261217-074424 |
| `engine.consumption` | 46 | ja | VALUE | `{"consumption":11984}` | session-20261217-074424 |
| `engine.electricVehicleMode` | 89 |  | OPEN | — | — |
| `engine.info` | 47 | ja | VALUE | `{"info":{"numberOfGears":6,"numberOfCylinders":4,"fuelType":6,"gearboxType":0…` | session-20261217-074424 |
| `engine.rangeCalc` | 88 | ja | OPEN | — | — |
| `engine.status` | 51 | ja | VALUE | `{"status":2}` | session-20261217-074424 |
| `engine.temperature` | 52 | ja | VALUE | `{"temperature":{"engine":43,"oil":26}}` | session-20261217-074424 |
| `engine.torque` | 53 | ja | VALUE | `{"torque":214}` | session-20261217-074424 |
| `entertainment.descriptionCurrentSource` | 620 |  | VALUE | `[redigiert]` | session-20261217-074424 |
| `entertainment.drive.blurayMemory` | 660 |  | VALUE | `[redigiert]` | session-20261216-080626 |
| `entertainment.drive.chapterList` | 652 |  | SENTINEL | `[redigiert]` | session-20261217-074424 |
| `entertainment.drive.colorButtonColorList` | 658 |  | VALUE | `[redigiert]` | session-20261216-080626 |
| `entertainment.drive.controlCurrentSource` | 656 |  | OPEN | — | — |
| `entertainment.drive.controlPlayback` | 650 |  | OPEN | — | — |
| `entertainment.drive.coverArt` | 646 |  | VALUE | `[redigiert]` | session-20261217-074424 |
| `entertainment.drive.language` | 654 |  | SENTINEL | `[redigiert]` | session-20261217-074424 |
| `entertainment.drive.mediabrowsing` | 661 |  | VALUE | `[redigiert]` | session-20261217-074424 |
| `entertainment.drive.pipSuppress` | 659 |  | SENTINEL | `[redigiert]` | session-20261217-074424 |
| `entertainment.drive.playList` | 648 |  | OPEN | — | — |
| `entertainment.drive.random` | 657 |  | VALUE | `[redigiert]` | session-20261217-074424 |
| `entertainment.drive.statusCurrentSource` | 647 |  | SENTINEL | `[redigiert]` | session-20261217-074424 |
| `entertainment.drive.statusMetaInfo` | 651 |  | VALUE | `[redigiert]` | session-20261217-074424 |
| `entertainment.drive.statusPlayback` | 649 |  | SENTINEL | `[redigiert]` | session-20261217-074424 |
| `entertainment.drive.subtitle` | 653 |  | SENTINEL | `[redigiert]` | session-20261217-074424 |
| `entertainment.drive.videoAngle` | 655 |  | SENTINEL | `[redigiert]` | session-20261217-074424 |
| `entertainment.md.browsingCapabilities` | 644 |  | SENTINEL | `[redigiert]` | session-20261217-074424 |
| `entertainment.md.controlPlayback` | 640 |  | OPEN | — | — |
| `entertainment.md.coverArt` | 636 |  | VALUE | `[redigiert]` | session-20261217-074424 |
| `entertainment.md.mediabrowsing` | 638 |  | VALUE | `[redigiert]` | session-20261217-074424 |
| `entertainment.md.playList` | 642 |  | OPEN | — | — |
| `entertainment.md.playingCapabilities` | 645 |  | SENTINEL | `[redigiert]` | session-20261217-074424 |
| `entertainment.md.random` | 643 |  | VALUE | `[redigiert]` | session-20261217-074424 |
| `entertainment.md.statusCurrentSource` | 637 |  | SENTINEL | `[redigiert]` | session-20261217-074424 |
| `entertainment.md.statusMetaInfo` | 641 |  | VALUE | `[redigiert]` | session-20261217-074424 |
| `entertainment.md.statusPlayback` | 639 |  | SENTINEL | `[redigiert]` | session-20261217-074424 |
| `entertainment.mediabrowsing` | 623 |  | OPEN | — | — |
| `entertainment.multimedia` | 54 |  | VALUE | `[redigiert]` | session-20261217-074424 |
| `entertainment.radioFrequency` | 55 |  | VALUE | `[redigiert]` | session-20261217-074424 |
| `entertainment.radioStation` | 56 |  | VALUE | `[redigiert]` | session-20261217-074424 |
| `entertainment.rhmi.coverArt` | 633 |  | OPEN | — | — |
| `entertainment.rhmi.providerLogo` | 634 |  | OPEN | — | — |
| `entertainment.rhmi.statusCurrentSource` | 632 |  | OPEN | — | — |
| `entertainment.rhmi.statusMetaInfo` | 635 |  | OPEN | — | — |
| `entertainment.statusAllowedSources` | 622 |  | SENTINEL | `[redigiert]` | session-20261217-074424 |
| `entertainment.statusAvailableSources` | 621 |  | SENTINEL | `[redigiert]` | session-20261217-074424 |
| `entertainment.tuner.coverArt` | 629 |  | VALUE | `[redigiert]` | session-20261217-074424 |
| `entertainment.tuner.epgEvent` | 630 |  | SENTINEL | `[redigiert]` | session-20261217-074424 |
| `entertainment.tuner.info` | 627 |  | VALUE | `[redigiert]` | session-20261217-074424 |
| `entertainment.tuner.playList` | 628 |  | OPEN | — | — |
| `entertainment.tuner.signalQuality` | 631 |  | SENTINEL | `[redigiert]` | session-20261217-074424 |
| `entertainment.tuner.statusCurrentSource` | 624 |  | SENTINEL | `[redigiert]` | session-20261217-074424 |
| `entertainment.tuner.statusMetaInfo` | 626 |  | VALUE | `[redigiert]` | session-20261217-074424 |
| `entertainment.tuner.statusPlayback` | 625 |  | SENTINEL | `[redigiert]` | session-20261217-074424 |
| `entertainment.video.controlCurrentSource` | 668 |  | OPEN | — | — |
| `entertainment.video.epgEvent` | 669 |  | SENTINEL | `[redigiert]` | session-20261217-074424 |
| `entertainment.video.language` | 667 |  | SENTINEL | `[redigiert]` | session-20261217-074424 |
| `entertainment.video.playList` | 664 |  | OPEN | — | — |
| `entertainment.video.signalQuality` | 670 |  | SENTINEL | `[redigiert]` | session-20261217-074424 |
| `entertainment.video.stationScan` | 672 |  | VALUE | `[redigiert]` | session-20261216-080626 |
| `entertainment.video.statusCurrentSource` | 662 |  | SENTINEL | `[redigiert]` | session-20261217-074424 |
| `entertainment.video.statusMetaInfo` | 665 |  | VALUE | `[redigiert]` | session-20261217-074424 |
| `entertainment.video.statusPlayback` | 663 |  | SENTINEL | `[redigiert]` | session-20261217-074424 |
| `entertainment.video.subtitle` | 666 |  | SENTINEL | `[redigiert]` | session-20261217-074424 |
| `entertainment.video.teletext` | 671 |  | VALUE | `[redigiert]` | session-20261217-074424 |
| `hmi.displayControl` | 682 |  | VALUE | `[redigiert]` | session-20261216-080626 |
| `hmi.graphicalContext` | 114 |  | VALUE | `[redigiert]` | session-20261217-074424 |
| `hmi.httpTransfer` | 683 |  | VALUE | `[redigiert]` | session-20261217-074424 |
| `hmi.iDrive` | 95 | ja | OPEN | — | — |
| `hmi.seeAllInfo` | 685 |  | EMPTY | — | session-20261217-074424 |
| `hmi.spellerInput` | 681 |  | OPEN | — | — |
| `hmi.statistic` | 684 |  | OPEN | — | — |
| `hmi.tts` | 113 |  | ERROR | `{"error":401}` | session-20261217-074424 |
| `hmi.videolock` | 680 |  | VALUE | `[redigiert]` | session-20261217-074424 |
| `mmi.rseAccess` | 686 |  | VALUE | `[redigiert]` | session-20261217-074424 |
| `navigation.GPSExtendedInfo` | 61 | ja | VALUE | `[redigiert]` | session-20261217-074424 |
| `navigation.GPSPosition` | 62 | ja | VALUE | `[redigiert]` | session-20261217-074424 |
| `navigation.currentPositionCountry` | 704 |  | ERROR | `{"error":401}` | session-20261217-074424 |
| `navigation.currentPositionDetailedInfo` | 57 | ja | ERROR | `{"error":401}` | session-20261217-074424 |
| `navigation.finalDestination` | 59 |  | OPEN | — | — |
| `navigation.finalDestinationDetailedInfo` | 60 |  | ERROR | `{"error":401}` | session-20261217-074424 |
| `navigation.getCABUrl` | 705 |  | VALUE | `[redigiert]` | session-20261216-080626 |
| `navigation.guidanceStatus` | 63 |  | ERROR | `{"error":401}` | session-20261217-074424 |
| `navigation.infoToFinalDestination` | 102 |  | ERROR | `{"error":401}` | session-20261217-074424 |
| `navigation.infoToNextDestination` | 65 |  | ERROR | `{"error":401}` | session-20261217-074424 |
| `navigation.mapFeature` | 701 |  | ERROR | `{"error":401}` | session-20261217-074424 |
| `navigation.naviguidanceinfo` | 718 |  | ERROR | `{"error":401}` | session-20261217-074424 |
| `navigation.nextDestination` | 66 |  | OPEN | — | — |
| `navigation.nextDestinationDetailedInfo` | 67 |  | ERROR | `{"error":401}` | session-20261217-074424 |
| `navigation.onlineAppInformation` | 716 |  | OPEN | — | — |
| `navigation.onlineStartUseCase.CountryInformation` | 712 |  | ERROR | `{"error":401}` | session-20261217-074424 |
| `navigation.onlineStartUseCase.IntermodalInformation` | 709 |  | ERROR | `{"error":401}` | session-20261217-074424 |
| `navigation.onlineStartUseCase.IntermodalRouteChange` | 710 |  | ERROR | `{"error":401}` | session-20261217-074424 |
| `navigation.onlineStartUseCase.IntermodalRouteInfo` | 711 |  | ERROR | `{"error":401}` | session-20261217-074424 |
| `navigation.onlineStartUseCase.OnlineSearch` | 708 |  | ERROR | `{"error":401}` | session-20261217-074424 |
| `navigation.onlineStartUseCase.POIEnrichment` | 706 |  | ERROR | `{"error":401}` | session-20261217-074424 |
| `navigation.onlineStartUseCase.PictureOnDestination` | 707 |  | ERROR | `{"error":401}` | session-20261217-074424 |
| `navigation.onlineStartUseCase.RouteInfoUploadBrowser` | 713 |  | ERROR | `{"error":401}` | session-20261217-074424 |
| `navigation.onlineStartUseCase.TripChoiceHMI` | 714 |  | ERROR | `{"error":401}` | session-20261217-074424 |
| `navigation.poiCategorySearch` | 717 |  | ERROR | `{"error":401}` | session-20261217-074424 |
| `navigation.requestJourneys` | 715 |  | ERROR | `{"error":401}` | session-20261217-074424 |
| `navigation.routeElapsedInfo` | 112 |  | ERROR | `{"error":401}` | session-20261217-074424 |
| `navigation.showDestination` | 703 |  | ERROR | `{"error":401}` | session-20261217-074424 |
| `navigation.triplist` | 702 |  | ERROR | `{"error":401}` | session-20261217-074424 |
| `navigation.units` | 103 |  | ERROR | `{"error":401}` | session-20261217-074424 |
| `navigation_GPSRawData` | 700 |  | ERROR | `{"error":400}` | session-20261217-074424 |
| `rhmi.lumValues` | 687 |  | SENTINEL | `[redigiert]` | session-20261217-074424 |
| `sensors.PDCRangeFront` | 72 |  | VALUE | `{"PDCRangeFront":{"outLeft":254,"left":254,"middleLeft":254,"middleRight":254…` | session-20261217-074424 |
| `sensors.PDCRangeFront2` | 115 |  | OPEN | — | — |
| `sensors.PDCRangeRear` | 73 |  | VALUE | `{"PDCRangeRear":{"outLeft":254,"left":185,"middleLeft":143,"middleRight":138,…` | session-20261217-074424 |
| `sensors.PDCRangeRear2` | 116 |  | OPEN | — | — |
| `sensors.PDCStatus` | 74 |  | VALUE | `{"PDCStatus":2}` | session-20261217-074424 |
| `sensors.SOCBatteryHybrid` | 93 | ja | SENTINEL | `{"SOCBatteryHybrid":255.0}` | session-20261217-074424 |
| `sensors.battery` | 68 | ja | VALUE | `{"battery":41}` | session-20261217-074424 |
| `sensors.batteryTemp` | 94 | ja | OPEN | — | — |
| `sensors.childSafetyLock` | 731 |  | OPEN | — | — |
| `sensors.doors` | 70 |  | VALUE | `{"doors":{"driver":0,"passenger":0,"driverRear":0,"passengerRear":0}}` | session-20261216-080626 |
| `sensors.fuel` | 71 | ja | VALUE | `{"fuel":{"range":732,"reserve":0,"tanklevel":44}}` | session-20261217-074424 |
| `sensors.lid` | 104 |  | VALUE | `{"lid":0}` | session-20261217-074424 |
| `sensors.seatOccupiedDriver` | 105 |  | VALUE | `{"seatOccupiedDriver":4}` | session-20261217-074424 |
| `sensors.seatOccupiedPassenger` | 76 |  | VALUE | `{"seatOccupiedPassenger":0}` | session-20261217-074424 |
| `sensors.seatOccupiedRearLeft` | 106 |  | VALUE | `{"seatOccupiedRearLeft":4}` | session-20261217-074424 |
| `sensors.seatOccupiedRearRight` | 107 |  | VALUE | `{"seatOccupiedRearRight":4}` | session-20261217-074424 |
| `sensors.seatbelt` | 77 |  | VALUE | `{"seatbelt":{"driverFront":1,"passengerFront":0,"driverRear":0,"passengerRear…` | session-20261217-074424 |
| `sensors.temperatureExterior` | 78 | ja | VALUE | `{"temperatureExterior":2.0}` | session-20261217-074424 |
| `sensors.temperatureInterior` | 79 | ja | VALUE | `{"temperatureInterior":10.0}` | session-20261217-074424 |
| `sensors.tirePressureWarning` | 730 |  | VALUE | `{"tirePressureWarning":{"status":0}}` | session-20261217-074424 |
| `sensors.trunk` | 81 |  | VALUE | `{"trunk":0}` | session-20261216-080626 |
| `specialvehicle.menucontrol` | 725 |  | ERROR | `{"error":401}` | session-20261217-074424 |
| `vehicle.country` | 82 | ja | VALUE | `{"country":3}` | session-20261217-074424 |
| `vehicle.dayNightChangeOver` | 740 |  | VALUE | `{"dayNightChangeOver":1}` | session-20261217-074424 |
| `vehicle.fasStatus` | 746 |  | VALUE | `[redigiert]` | session-20261217-074424 |
| `vehicle.fastCharging` | 748 |  | OPEN | — | — |
| `vehicle.interactionDetection` | 741 |  | OPEN | — | — |
| `vehicle.language` | 83 | ja | VALUE | `{"language":1}` | session-20261216-075256 |
| `vehicle.partType` | 747 |  | OPEN | — | — |
| `vehicle.partialNetworkRequest` | 743 |  | OPEN | — | — |
| `vehicle.powerStateHeadUnit` | 742 |  | OPEN | — | — |
| `vehicle.statePWF` | 744 |  | OPEN | — | — |
| `vehicle.systemTime` | 108 |  | OPEN | — | — |
| `vehicle.time` | 109 | ja | OPEN | — | — |
| `vehicle.type` | 84 | ja | OPEN | — | — |
| `vehicle.unitSpeed` | 85 |  | OPEN | — | — |
| `vehicle.units` | 86 | ja | OPEN | — | — |
| `vehicle.userTimeZone` | 745 |  | OPEN | — | — |
