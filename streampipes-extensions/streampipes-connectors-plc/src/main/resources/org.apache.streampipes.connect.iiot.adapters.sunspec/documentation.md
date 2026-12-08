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

## Description

Reads PV inverters, energy meters, MPPT inputs and battery storage that implement the
[SunSpec](https://sunspec.org) information model over Modbus TCP. Most inverter vendors support it,
for example SMA, Fronius, SolarEdge, Huawei, Kostal and Sungrow.

Unlike the generic Modbus adapter, you do not map registers by hand. The adapter finds the
device's SunSpec models, reads each model in one request and emits named values with their scale
factors already applied.

Supported models:

| Model | Content | Field prefix |
| --- | --- | --- |
| 1 | Common: manufacturer, model, serial number | `common` |
| 101, 102, 103 | Inverter, single, split and three phase (integer + scale factor) | `inverter` |
| 111, 112, 113 | Inverter, single, split and three phase (float) | `inverter` |
| 120 | Nameplate ratings | `nameplate` |
| 124 | Basic storage controls | `storage` |
| 160 | Multiple MPPT inputs | `mppt` |
| 201 – 204 | AC meter (integer + scale factor) | `meter` |
| 211 – 214 | AC meter (float) | `meter` |

Other models on the device are skipped.

***

## Configuration

### Host and Port

IP address or host name of the device and its Modbus TCP port, usually `502`.
SunSpec over Modbus usually has to be switched on in the device settings first.

### Unit ID

The Modbus unit identifier of the SunSpec device. Common values are `1` for Fronius inverters,
`240` for a Fronius smart meter and `126` for SMA devices. A meter that is connected through an
inverter often has its own unit ID.

### Base Address

The register address where the SunSpec map starts with the marker `SunS`. **Auto** tries
40000, 0 and 50000, in that order.

### Polling Interval (ms)

How often the device is read, in milliseconds. The minimum is 100 ms.

### Models

The models found on the device are listed once host, port, unit ID and base address are set,
all selected at first. Select the models you want to read. If you select none, every supported
model is read.

### Apply Scale Factors

SunSpec integer models store values together with a scale factor: a value of `2314` with a scale
factor of `-1` means `231.4`. When this option is on, the adapter applies the scale factors and
leaves the scale factor fields out. When it is off, the raw values and the `*_SF` fields are emitted.

### Add Status Labels

For status values such as the inverter operating state `St`, adds a text field with the name of
the state, e.g. `inverter_St_label = MPPT`.

***

## Output

Each event has a `timestamp` and one field per point, named `<prefix>_<point>` with the SunSpec
point name, e.g. `inverter_W` (AC power in W), `inverter_WH` (lifetime energy in Wh),
`inverter_PhVphA` (phase voltage AN in V) or `meter_TotWhImp` (imported energy in Wh).
Inputs of the MPPT model are numbered: `mppt_module_1_DCW`, `mppt_module_2_DCW`.
If a device has two models of the same kind, the second one gets a number, e.g. `meter2_W`.

Points the device marks as not implemented are left out of the event.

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

The SunSpec model definitions are taken from the SunSpec models repository
(https://github.com/sunspec/models), Apache License 2.0.
