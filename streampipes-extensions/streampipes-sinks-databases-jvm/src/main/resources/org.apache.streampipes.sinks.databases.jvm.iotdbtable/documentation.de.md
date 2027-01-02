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

## Apache IoTDB (Tabellenmodell)

<p align="center"> 
    <img src="icon.png" width="150px;" class="pe-image-documentation"/>
</p>

***

## Beschreibung

Speichert Ereignisse im Tabellenmodell von IoTDB 2.x in einer Tabelle einer [Apache-IoTDB](https://iotdb.apache.org/)-Datenbank.

Jedes Ereignis wird als eine Zeile geschrieben:

* die ausgewählte Zeitstempel-Eigenschaft wird in die `TIME`-Spalte geschrieben,
* die ausgewählten Tag-Felder werden in `TAG`-Spalten geschrieben,
* die ausgewählten Attribut-Felder werden in `ATTRIBUTE`-Spalten geschrieben,
* alle weiteren Eigenschaften der obersten Ebene werden in `FIELD`-Spalten geschrieben.

Die Spalten verwenden die Laufzeitnamen der Ereigniseigenschaften. Tag- und Attributwerte werden als `STRING` gespeichert.
Die Feldtypen werden aus dem Ereignisschema abgeleitet:

| Typ der Ereigniseigenschaft | IoTDB-Typ |
|-----------------------------|-----------|
| Boolean                     | `BOOLEAN` |
| Integer                     | `INT32`   |
| Long                        | `INT64`   |
| Float                       | `FLOAT`   |
| Double                      | `DOUBLE`  |
| String und andere           | `STRING`  |

Verschachtelte Eigenschaften und Listen werden nicht geschrieben.

Zeitstempel werden als Millisekunden interpretiert und in die auf dem IoTDB-Server konfigurierte Zeitstempelgenauigkeit umgerechnet.

***

## Erforderliche Eingabe

Das Ereignis muss eine Zeitstempel-Eigenschaft enthalten.

***

## Konfiguration

### Hostname

Der Hostname der IoTDB-Instanz.

### Port

Der Port der IoTDB-Instanz (Standard 6667).

### Benutzername

Der Benutzername für den IoTDB-Server.

### Passwort

Das Passwort für den IoTDB-Server.

### Datenbank

Der Name einer bestehenden Datenbank im Tabellenmodell.

### Tabelle

Der Name der Tabelle, in der Ereignisse gespeichert werden.

### Batchgröße

Die maximale Anzahl an Ereignissen, die in einer Anfrage an IoTDB geschrieben werden.

### Schreibintervall (ms)

Gepufferte Ereignisse werden spätestens nach diesem Intervall geschrieben. Mit `0` wird nur geschrieben, wenn der Batch voll ist oder die Pipeline stoppt.

### Zeitstempel

Die Ereigniseigenschaft, die in die `TIME`-Spalte geschrieben wird.

### Tag-Felder

Ereigniseigenschaften, die in `TAG`-Spalten geschrieben werden.

### Attribut-Felder

Ereigniseigenschaften, die in `ATTRIBUTE`-Spalten geschrieben werden.

## Ausgabe

(nicht zutreffend für Datensenken)
