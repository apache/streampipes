<!--
  ~ Licensed to the Apache Software Foundation (ASF) under one or more
  ~ contributor license agreements.  See the NOTICE file distributed with
  ~ this work for additional information regarding copyright ownership.
  ~ The ASF licenses this file to You under the Apache License, Version 2.0
  ~ (the "License"); you may not use this file except in compliance with
  ~ the License.  You may obtain a copy of the License at
  ~
  ~    http://www.apache.org/licenses/LICENSE-2.0
  ~
  ~ Unless required by applicable law or agreed to in writing, software
  ~ distributed under the License is distributed on an "AS IS" BASIS,
  ~ WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
  ~ See the License for the specific language governing permissions and
  ~ limitations under the License.
  ~
  -->

## SunSpec (Modbus TCP)

<p align="center"> 
    <img src="icon.png" width="150px;" class="pe-image-documentation"/>
</p>

***

## Beschreibung

Liest PV-Wechselrichter, Energiezähler, MPPT-Eingänge und Batteriespeicher, die das
[SunSpec](https://sunspec.org)-Informationsmodell über Modbus TCP umsetzen. Die meisten
Wechselrichterhersteller unterstützen es, zum Beispiel SMA, Fronius, SolarEdge, Huawei, Kostal und
Sungrow.

Anders als beim generischen Modbus-Adapter müssen keine Register von Hand zugeordnet werden. Der
Adapter findet die SunSpec-Modelle des Geräts, liest jedes Modell mit einer Anfrage und gibt
benannte Werte aus, auf die die Skalierungsfaktoren bereits angewendet sind.

Unterstützte Modelle:

| Modell | Inhalt | Feldpräfix |
| --- | --- | --- |
| 1 | Allgemein: Hersteller, Modell, Seriennummer | `common` |
| 101, 102, 103 | Wechselrichter, ein-, zwei- und dreiphasig (Ganzzahl + Skalierungsfaktor) | `inverter` |
| 111, 112, 113 | Wechselrichter, ein-, zwei- und dreiphasig (Gleitkomma) | `inverter` |
| 120 | Typenschild-Nennwerte | `nameplate` |
| 124 | Grundlegende Speichersteuerung | `storage` |
| 160 | Mehrere MPPT-Eingänge | `mppt` |
| 201 – 204 | AC-Zähler (Ganzzahl + Skalierungsfaktor) | `meter` |
| 211 – 214 | AC-Zähler (Gleitkomma) | `meter` |

Andere Modelle des Geräts werden übersprungen.

***

## Konfiguration

### Host und Port

IP-Adresse oder Hostname des Geräts und sein Modbus-TCP-Port, meist `502`.
SunSpec über Modbus muss in den Geräteeinstellungen meist zuerst eingeschaltet werden.

### Unit-ID

Die Modbus-Unit-ID des SunSpec-Geräts. Übliche Werte sind `1` für Fronius-Wechselrichter, `240`
für einen Fronius Smart Meter und `126` für SMA-Geräte. Ein über den Wechselrichter angebundener
Zähler hat oft eine eigene Unit-ID.

### Basisadresse

Die Registeradresse, an der die SunSpec-Daten mit der Kennung `SunS` beginnen. **Auto** probiert
40000, 0 und 50000 in dieser Reihenfolge.

### Abfrageintervall (ms)

Wie oft das Gerät gelesen wird, in Millisekunden. Das Minimum ist 100 ms.

### Modelle

Sobald Host, Port, Unit-ID und Basisadresse gesetzt sind, werden die auf dem Gerät gefundenen
Modelle angezeigt, anfangs alle ausgewählt. Wählen Sie die zu lesenden Modelle aus. Ohne Auswahl
werden alle unterstützten Modelle gelesen.

### Skalierungsfaktoren anwenden

SunSpec-Ganzzahlmodelle speichern Werte zusammen mit einem Skalierungsfaktor: Ein Wert von `2314`
mit dem Skalierungsfaktor `-1` bedeutet `231.4`. Ist die Option an, wendet der Adapter die
Skalierungsfaktoren an und lässt deren Felder weg. Ist sie aus, werden die Rohwerte und die
`*_SF`-Felder ausgegeben.

### Statusnamen hinzufügen

Fügt für Statuswerte wie den Betriebszustand `St` des Wechselrichters ein Textfeld mit dem Namen
des Zustands hinzu, z. B. `inverter_St_label = MPPT`.

***

## Ausgabe

Jedes Ereignis hat einen `timestamp` und ein Feld je Datenpunkt, benannt `<präfix>_<punkt>` mit
dem SunSpec-Punktnamen, z. B. `inverter_W` (AC-Leistung in W), `inverter_WH` (Gesamtenergie in
Wh), `inverter_PhVphA` (Phasenspannung AN in V) oder `meter_TotWhImp` (bezogene Energie in Wh).
Eingänge des MPPT-Modells sind nummeriert: `mppt_module_1_DCW`, `mppt_module_2_DCW`.
Hat ein Gerät zwei Modelle derselben Art, erhält das zweite eine Nummer, z. B. `meter2_W`.

Datenpunkte, die das Gerät als nicht implementiert kennzeichnet, fehlen im Ereignis.

```json
{
  "timestamp": 1765190400000,
  "common_Mn": "Fronius",
  "common_SN": "31234567",
  "inverter_W": 452.3,
  "inverter_WH": 18234011,
  "inverter_PhVphA": 231.4,
  "inverter_Hz": 49.98,
  "inverter_St": 4,
  "mppt_module_1_DCW": 240.1,
  "mppt_module_2_DCW": 221.7,
  "meter_W": -1830.0
}
```

Die SunSpec-Modelldefinitionen stammen aus dem SunSpec-Modell-Repository
(https://github.com/sunspec/models), Apache License 2.0.
