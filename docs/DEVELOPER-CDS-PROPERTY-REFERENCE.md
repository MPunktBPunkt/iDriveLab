# CDS — Property-Referenz (Kit / AAIdrive / iDriveLab)

Stand: **automatisch generiert** aus `IDriveConnectKit/CDSProperty.kt` + Inbox `cds.jsonl`. **264** Properties (ohne `vehicle.VIN`), **44** in AAIdrive „Fahrzeuginformationen“, **31** mit gemessenem Beispiel, **233** noch **OPEN**.

## Abruf (identisch AAIdrive)

Nach SAS und `cds_create` (Handle aus `_result_cds_create`):

1. `cds_addPropertyChangedEventHandler(handle, ident, propertyName, intervalLimit)`
2. `cds_getPropertyAsync(handle, ident, propertyName)`

Etch-Namen gehasht in `:protocol` (`MenuCalls`). Idents unten als String wie am Wire.

Details: [DEVELOPER-CDS.md](DEVELOPER-CDS.md) · Labor-Probe: `probe-f20-lab.json` lädt diesen Katalog.

AAIdrive-Referenz-UI: Screenshots in iDriveSim `Pictures/aaidrive-*.jpg`.

Katalog-JSON: [examples/cds-property-catalog.json](examples/cds-property-catalog.json).

Regenerieren: `python3 scripts/sync-cds-catalog-from-kit.py`

## Matrix

| propertyName (CDS key) | ident | AAIdrive UI | Beispiel / Status |
|------------------------|------:|:-----------:|-------------------|
| `api.carcloud` | 118 |  | **OPEN** |
| `api.startJSApp` | 119 |  | **OPEN** |
| `atm.atmSettings` | 688 |  | **OPEN** |
| `cds.apiRegistry` | 117 |  | **OPEN** |
| `climate.ACCompressor` | 1 | ja | **OPEN** |
| `climate.ACMode` | 3 | ja | **OPEN** |
| `climate.ACSystemTemperatures` | 4 | ja | **OPEN** |
| `climate.airConditionerCompressor` | 97 | ja | **OPEN** |
| `climate.armRestHeating` | 512 |  | **OPEN** |
| `climate.driverSettings` | 5 |  | **OPEN** |
| `climate.fondSettings` | 506 |  | **OPEN** |
| `climate.passengerSettings` | 6 |  | **OPEN** |
| `climate.residualHeat` | 7 |  | **OPEN** |
| `climate.seatAutoClimateDR` | 508 |  | **OPEN** |
| `climate.seatAutoClimateDRR` | 510 |  | **OPEN** |
| `climate.seatAutoClimatePS` | 509 |  | **OPEN** |
| `climate.seatAutoClimatePSR` | 511 |  | **OPEN** |
| `climate.seatClimate` | 502 |  | **OPEN** |
| `climate.seatClimateDRR` | 504 |  | **OPEN** |
| `climate.seatClimatePSR` | 505 |  | **OPEN** |
| `climate.seatClimatePassenger` | 503 |  | **OPEN** |
| `climate.seatHeatDRR` | 500 |  | **OPEN** |
| `climate.seatHeatDriver` | 8 |  | **OPEN** |
| `climate.seatHeatPSR` | 501 |  | **OPEN** |
| `climate.seatHeatPassenger` | 9 |  | **OPEN** |
| `climate.ventilation` | 507 |  | **OPEN** |
| `comfort.ambientColour` | 530 |  | **OPEN** |
| `comfort.ambientLight` | 529 |  | **OPEN** |
| `comfort.bodyTraining` | 531 |  | **OPEN** |
| `comfort.bodyTrainingStatus` | 532 |  | **OPEN** |
| `comfort.scentGenerator` | 528 |  | **OPEN** |
| `comfort.seatControlDRR` | 522 |  | **OPEN** |
| `comfort.seatControlPS` | 521 |  | **OPEN** |
| `comfort.seatControlPSR` | 523 |  | **OPEN** |
| `comfort.seatControlRR` | 525 |  | **OPEN** |
| `comfort.seatLumbarRL` | 526 |  | **OPEN** |
| `comfort.seatLumbarRR` | 527 |  | **OPEN** |
| `comfort.seatMassageRL` | 524 |  | **OPEN** |
| `comfort.seatMemory` | 533 |  | **OPEN** |
| `communication.atmId` | 558 |  | **OPEN** |
| `communication.call` | 545 |  | **OPEN** |
| `communication.callAvailability` | 555 |  | **OPEN** |
| `communication.callDuration0` | 551 |  | **OPEN** |
| `communication.callDuration1` | 552 |  | **OPEN** |
| `communication.callInfo0` | 553 |  | **OPEN** |
| `communication.callInfo1` | 554 |  | **OPEN** |
| `communication.callStatus0` | 547 |  | **OPEN** |
| `communication.callStatus1` | 548 |  | **OPEN** |
| `communication.contactDetail` | 541 |  | **OPEN** |
| `communication.contactList` | 540 |  | **OPEN** |
| `communication.contactPicture` | 542 |  | **OPEN** |
| `communication.contactServiceProvider` | 543 |  | **OPEN** |
| `communication.controlCall` | 544 |  | **OPEN** |
| `communication.controlPhone` | 549 |  | **OPEN** |
| `communication.currentCallInfo` | 10 |  | **OPEN** |
| `communication.gsmSIAStatus` | 556 |  | **OPEN** |
| `communication.infoPlus` | 557 |  | **OPEN** |
| `communication.lastCallInfo` | 11 |  | **OPEN** |
| `communication.phone` | 550 |  | **OPEN** |
| `communication.phoneStatus` | 546 |  | **OPEN** |
| `controls.convertibleTop` | 12 |  | **OPEN** |
| `controls.cruiseControl` | 13 |  | **OPEN** |
| `controls.defrostRear` | 15 |  | **OPEN** |
| `controls.headlights` | 16 | ja | **OPEN** |
| `controls.lights` | 18 | ja | **OPEN** |
| `controls.shadowingRoof` | 582 |  | **OPEN** |
| `controls.startStopLEDs` | 98 |  | **OPEN** |
| `controls.startStopStatus` | 20 |  | **OPEN** |
| `controls.sunblind` | 583 |  | **OPEN** |
| `controls.sunroof` | 21 | ja | **OPEN** |
| `controls.sunroof2` | 580 |  | **OPEN** |
| `controls.tcProxy` | 581 |  | **OPEN** |
| `controls.turnSignal` | 22 |  | **OPEN** |
| `controls.windowDriverFront` | 23 | ja | **OPEN** |
| `controls.windowDriverRear` | 24 | ja | **OPEN** |
| `controls.windowPassengerFront` | 25 | ja | **OPEN** |
| `controls.windowPassengerRear` | 26 | ja | **OPEN** |
| `controls.windshieldWiper` | 27 |  | **OPEN** |
| `driving.DSCActive` | 35 |  | **OPEN** |
| `driving.FDRControl` | 100 |  | **OPEN** |
| `driving.SOCHoldState` | 90 |  | **OPEN** |
| `driving.acceleration` | 28 |  | **OPEN** |
| `driving.acceleratorPedal` | 29 |  | **OPEN** |
| `driving.averageConsumption` | 30 | ja | **OPEN** |
| `driving.averageSpeed` | 31 | ja | **OPEN** |
| `driving.brakeContact` | 32 |  | **OPEN** |
| `driving.clutchPedal` | 34 |  | **OPEN** |
| `driving.displayRangeElectricVehicle` | 92 | ja | **OPEN** |
| `driving.drivingStyle` | 110 | ja | **OPEN** |
| `driving.ecoRange` | 99 |  | **OPEN** |
| `driving.ecoRangeWon` | 96 | ja | **OPEN** |
| `driving.ecoTip` | 36 |  | **OPEN** |
| `driving.electricalPowerDistribution` | 91 |  | **OPEN** |
| `driving.envLearning` | 606 |  | **OPEN** |
| `driving.gear` | 37 | ja | `{"gear":0}` (session-20261212-135440) |
| `driving.keyNumber` | 101 |  | **OPEN** |
| `driving.keyPosition` | 38 |  | **OPEN** |
| `driving.laneBoundaries` | 603 |  | **OPEN** |
| `driving.laneBoundariesLoFrq` | 602 |  | **OPEN** |
| `driving.laneChange` | 604 |  | **OPEN** |
| `driving.mode` | 45 | ja | `{"mode":4}` (session-20261212-135440) |
| `driving.mode35up` | 590 |  | **OPEN** |
| `driving.odometer` | 39 | ja | `{"odometer":144466}` (session-20261212-135440) |
| `driving.orInfo` | 598 |  | **OPEN** |
| `driving.orNPITextMessage` | 597 |  | **OPEN** |
| `driving.parkingBrake` | 40 | ja | `{"parkingBrake":-1}` (session-20261212-135440) |
| `driving.rsConfigStatus` | 596 |  | **OPEN** |
| `driving.shiftIndicator` | 41 |  | `{"shiftIndicator":0}` (session-20261212-135440) |
| `driving.signRecognitionFrontCamera` | 605 |  | **OPEN** |
| `driving.sliActualSpeedLimitInfo` | 601 |  | **OPEN** |
| `driving.sliNextSpeedLimitRecognition` | 600 |  | **OPEN** |
| `driving.sliTextMessage` | 599 |  | **OPEN** |
| `driving.speedActual` | 42 | ja | `{"speedActual":0}` (session-20261212-135440) |
| `driving.speedDisplayed` | 43 | ja | `{"speedDisplayed":0}` (session-20261212-135440) |
| `driving.steeringWheel` | 44 |  | `{"steeringWheel":0}` (session-20261212-135440) |
| `driving.trafficSignInfo1` | 591 |  | **OPEN** |
| `driving.trafficSignInfo2` | 592 |  | **OPEN** |
| `driving.trafficSignInfo3` | 593 |  | **OPEN** |
| `driving.trafficSignInfo4` | 594 |  | **OPEN** |
| `driving.trafficSignInfoVisibility` | 595 |  | **OPEN** |
| `engine.RPMSpeed` | 50 | ja | `{"RPMSpeed":831}` (session-20261212-135440) |
| `engine.consumption` | 46 | ja | **OPEN** |
| `engine.electricVehicleMode` | 89 |  | **OPEN** |
| `engine.info` | 47 | ja | `{"numberOfGears":6,"numberOfCylinders":4,"fuelType":6,"gearboxType":0,"displa…` (session-20261212-135440) |
| `engine.rangeCalc` | 88 | ja | **OPEN** |
| `engine.status` | 51 | ja | **OPEN** |
| `engine.temperature` | 52 | ja | `{"engine":68,"oil":67}` (session-20261212-135440) |
| `engine.torque` | 53 | ja | **OPEN** |
| `entertainment.descriptionCurrentSource` | 620 |  | **OPEN** |
| `entertainment.drive.blurayMemory` | 660 |  | **OPEN** |
| `entertainment.drive.chapterList` | 652 |  | **OPEN** |
| `entertainment.drive.colorButtonColorList` | 658 |  | **OPEN** |
| `entertainment.drive.controlCurrentSource` | 656 |  | **OPEN** |
| `entertainment.drive.controlPlayback` | 650 |  | **OPEN** |
| `entertainment.drive.coverArt` | 646 |  | **OPEN** |
| `entertainment.drive.language` | 654 |  | **OPEN** |
| `entertainment.drive.mediabrowsing` | 661 |  | **OPEN** |
| `entertainment.drive.pipSuppress` | 659 |  | **OPEN** |
| `entertainment.drive.playList` | 648 |  | **OPEN** |
| `entertainment.drive.random` | 657 |  | **OPEN** |
| `entertainment.drive.statusCurrentSource` | 647 |  | **OPEN** |
| `entertainment.drive.statusMetaInfo` | 651 |  | **OPEN** |
| `entertainment.drive.statusPlayback` | 649 |  | **OPEN** |
| `entertainment.drive.subtitle` | 653 |  | **OPEN** |
| `entertainment.drive.videoAngle` | 655 |  | **OPEN** |
| `entertainment.md.browsingCapabilities` | 644 |  | **OPEN** |
| `entertainment.md.controlPlayback` | 640 |  | **OPEN** |
| `entertainment.md.coverArt` | 636 |  | **OPEN** |
| `entertainment.md.mediabrowsing` | 638 |  | **OPEN** |
| `entertainment.md.playList` | 642 |  | **OPEN** |
| `entertainment.md.playingCapabilities` | 645 |  | **OPEN** |
| `entertainment.md.random` | 643 |  | **OPEN** |
| `entertainment.md.statusCurrentSource` | 637 |  | **OPEN** |
| `entertainment.md.statusMetaInfo` | 641 |  | **OPEN** |
| `entertainment.md.statusPlayback` | 639 |  | **OPEN** |
| `entertainment.mediabrowsing` | 623 |  | **OPEN** |
| `entertainment.multimedia` | 54 |  | **OPEN** |
| `entertainment.radioFrequency` | 55 |  | **OPEN** |
| `entertainment.radioStation` | 56 |  | **OPEN** |
| `entertainment.rhmi.coverArt` | 633 |  | **OPEN** |
| `entertainment.rhmi.providerLogo` | 634 |  | **OPEN** |
| `entertainment.rhmi.statusCurrentSource` | 632 |  | **OPEN** |
| `entertainment.rhmi.statusMetaInfo` | 635 |  | **OPEN** |
| `entertainment.statusAllowedSources` | 622 |  | **OPEN** |
| `entertainment.statusAvailableSources` | 621 |  | **OPEN** |
| `entertainment.tuner.coverArt` | 629 |  | **OPEN** |
| `entertainment.tuner.epgEvent` | 630 |  | **OPEN** |
| `entertainment.tuner.info` | 627 |  | **OPEN** |
| `entertainment.tuner.playList` | 628 |  | **OPEN** |
| `entertainment.tuner.signalQuality` | 631 |  | **OPEN** |
| `entertainment.tuner.statusCurrentSource` | 624 |  | **OPEN** |
| `entertainment.tuner.statusMetaInfo` | 626 |  | **OPEN** |
| `entertainment.tuner.statusPlayback` | 625 |  | **OPEN** |
| `entertainment.video.controlCurrentSource` | 668 |  | **OPEN** |
| `entertainment.video.epgEvent` | 669 |  | **OPEN** |
| `entertainment.video.language` | 667 |  | **OPEN** |
| `entertainment.video.playList` | 664 |  | **OPEN** |
| `entertainment.video.signalQuality` | 670 |  | **OPEN** |
| `entertainment.video.stationScan` | 672 |  | **OPEN** |
| `entertainment.video.statusCurrentSource` | 662 |  | **OPEN** |
| `entertainment.video.statusMetaInfo` | 665 |  | **OPEN** |
| `entertainment.video.statusPlayback` | 663 |  | **OPEN** |
| `entertainment.video.subtitle` | 666 |  | **OPEN** |
| `entertainment.video.teletext` | 671 |  | **OPEN** |
| `hmi.displayControl` | 682 |  | **OPEN** |
| `hmi.graphicalContext` | 114 |  | `{"visibleContext":20,"focusIndex":884,"listIndex":1,"widgetType":"LT_Button_1…` (session-20261212-135440) |
| `hmi.httpTransfer` | 683 |  | **OPEN** |
| `hmi.iDrive` | 95 | ja | `{"iDrive":5}` (session-20261212-135440) |
| `hmi.seeAllInfo` | 685 |  | **OPEN** |
| `hmi.spellerInput` | 681 |  | **OPEN** |
| `hmi.statistic` | 684 |  | **OPEN** |
| `hmi.tts` | 113 |  | **OPEN** |
| `hmi.videolock` | 680 |  | **OPEN** |
| `mmi.rseAccess` | 686 |  | **OPEN** |
| `navigation.GPSExtendedInfo` | 61 | ja | **OPEN** |
| `navigation.GPSPosition` | 62 | ja | `{"latitude":47.940803,"longitude":10.30222,"altitude":657,"heading":180.0,"sp…` (session-20261212-135440) |
| `navigation.currentPositionCountry` | 704 |  | **OPEN** |
| `navigation.currentPositionDetailedInfo` | 57 | ja | **OPEN** |
| `navigation.finalDestination` | 59 |  | **OPEN** |
| `navigation.finalDestinationDetailedInfo` | 60 |  | **OPEN** |
| `navigation.getCABUrl` | 705 |  | **OPEN** |
| `navigation.guidanceStatus` | 63 |  | `{"guidanceStatus":0}` (session-20261212-135440) |
| `navigation.infoToFinalDestination` | 102 |  | **OPEN** |
| `navigation.infoToNextDestination` | 65 |  | **OPEN** |
| `navigation.mapFeature` | 701 |  | **OPEN** |
| `navigation.naviguidanceinfo` | 718 |  | **OPEN** |
| `navigation.nextDestination` | 66 |  | **OPEN** |
| `navigation.nextDestinationDetailedInfo` | 67 |  | **OPEN** |
| `navigation.onlineAppInformation` | 716 |  | **OPEN** |
| `navigation.onlineStartUseCase.CountryInformation` | 712 |  | **OPEN** |
| `navigation.onlineStartUseCase.IntermodalInformation` | 709 |  | **OPEN** |
| `navigation.onlineStartUseCase.IntermodalRouteChange` | 710 |  | **OPEN** |
| `navigation.onlineStartUseCase.IntermodalRouteInfo` | 711 |  | **OPEN** |
| `navigation.onlineStartUseCase.OnlineSearch` | 708 |  | **OPEN** |
| `navigation.onlineStartUseCase.POIEnrichment` | 706 |  | **OPEN** |
| `navigation.onlineStartUseCase.PictureOnDestination` | 707 |  | **OPEN** |
| `navigation.onlineStartUseCase.RouteInfoUploadBrowser` | 713 |  | **OPEN** |
| `navigation.onlineStartUseCase.TripChoiceHMI` | 714 |  | **OPEN** |
| `navigation.poiCategorySearch` | 717 |  | **OPEN** |
| `navigation.requestJourneys` | 715 |  | **OPEN** |
| `navigation.routeElapsedInfo` | 112 |  | **OPEN** |
| `navigation.showDestination` | 703 |  | **OPEN** |
| `navigation.triplist` | 702 |  | **OPEN** |
| `navigation.units` | 103 |  | **OPEN** |
| `navigation_GPSRawData` | 700 |  | **OPEN** |
| `rhmi.lumValues` | 687 |  | **OPEN** |
| `sensors.PDCRangeFront` | 72 |  | **OPEN** |
| `sensors.PDCRangeFront2` | 115 |  | **OPEN** |
| `sensors.PDCRangeRear` | 73 |  | **OPEN** |
| `sensors.PDCRangeRear2` | 116 |  | **OPEN** |
| `sensors.PDCStatus` | 74 |  | **OPEN** |
| `sensors.SOCBatteryHybrid` | 93 | ja | **OPEN** |
| `sensors.battery` | 68 | ja | `{"battery":38}` (session-20261212-135440) |
| `sensors.batteryTemp` | 94 | ja | **OPEN** |
| `sensors.childSafetyLock` | 731 |  | **OPEN** |
| `sensors.doors` | 70 |  | `{"doors":0}` (session-20261212-135440) |
| `sensors.fuel` | 71 | ja | `{"range":187,"reserve":0,"tanklevel":11}` (session-20261212-135440) |
| `sensors.lid` | 104 |  | **OPEN** |
| `sensors.seatOccupiedDriver` | 105 |  | **OPEN** |
| `sensors.seatOccupiedPassenger` | 76 |  | **OPEN** |
| `sensors.seatOccupiedRearLeft` | 106 |  | **OPEN** |
| `sensors.seatOccupiedRearRight` | 107 |  | **OPEN** |
| `sensors.seatbelt` | 77 |  | `{"seatbelt":0}` (session-20261212-135440) |
| `sensors.temperatureExterior` | 78 | ja | `{"temperatureExterior":5.0}` (session-20261212-135440) |
| `sensors.temperatureInterior` | 79 | ja | `{"temperatureInterior":20.8}` (session-20261212-135440) |
| `sensors.tirePressureWarning` | 730 |  | **OPEN** |
| `sensors.trunk` | 81 |  | `{"trunk":0}` (session-20261212-135440) |
| `specialvehicle.menucontrol` | 725 |  | **OPEN** |
| `vehicle.country` | 82 | ja | `{"country":4}` (session-20261212-135440) |
| `vehicle.dayNightChangeOver` | 740 |  | **OPEN** |
| `vehicle.fasStatus` | 746 |  | **OPEN** |
| `vehicle.fastCharging` | 748 |  | **OPEN** |
| `vehicle.interactionDetection` | 741 |  | **OPEN** |
| `vehicle.language` | 83 | ja | `{"language":1}` (session-20261212-135440) |
| `vehicle.partType` | 747 |  | **OPEN** |
| `vehicle.partialNetworkRequest` | 743 |  | **OPEN** |
| `vehicle.powerStateHeadUnit` | 742 |  | `{"powerStateHeadUnit":0}` (session-20261212-135440) |
| `vehicle.statePWF` | 744 |  | `{"statePWF":0}` (session-20261212-135440) |
| `vehicle.systemTime` | 108 |  | `{"systemTime":0}` (session-20261212-135440) |
| `vehicle.time` | 109 | ja | `{"time":0}` (session-20261212-135440) |
| `vehicle.type` | 84 | ja | `{"type":15}` (session-20261212-135440) |
| `vehicle.unitSpeed` | 85 |  | `{"unitSpeed":0}` (session-20261212-135440) |
| `vehicle.units` | 86 | ja | `{"units":0}` (session-20261212-135440) |
| `vehicle.userTimeZone` | 745 |  | **OPEN** |
