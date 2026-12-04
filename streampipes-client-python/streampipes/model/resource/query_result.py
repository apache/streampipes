#
# Licensed to the Apache Software Foundation (ASF) under one or more
# contributor license agreements.  See the NOTICE file distributed with
# this work for additional information regarding copyright ownership.
# The ASF licenses this file to You under the Apache License, Version 2.0
# (the "License"); you may not use this file except in compliance with
# the License.  You may obtain a copy of the License at
#
#    http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.
#

from typing import Any, Literal

import pandas as pd
from pydantic import Field, StrictInt, StrictStr

from streampipes.model.resource import DataSeries
from streampipes.model.resource.exceptions import StreamPipesUnsupportedDataSeries
from streampipes.model.resource.resource import Resource

__all__ = [
    "QueryResult",
]


class QueryResult(Resource):
    """Implementation of a resource for query result.
    This resource defines the data model used by its resource container(`model.container.Datasets`).
    It inherits from Pydantic's BaseModel to get all its superpowers,
    which are used to parse, validate the API response and to easily switch between
    the Python representation (both serialized and deserialized) and Java representation (serialized only).
    """

    def convert_to_pandas_representation(self) -> dict[str, list[str] | list[list[Any]]]:
        """Returns the dictionary representation of a data lake series
        to be used when creating a pandas Dataframe.

        It contains only the "header rows" (the column names) and "rows" that contain the actual data.
        Grouped results get one extra column per group tag, so rows from different groups stay distinguishable.

        Returns
        -------
        dict
            Dictionary with the keys `headers` and `rows`

        Raises
        ------
        StreamPipesUnsupportedDataLakeSeries
            If the query result returned by the StreamPipes API cannot be converted to the pandas representation

        """
        for series in self.all_data_series:
            if self.headers != series.headers:
                raise StreamPipesUnsupportedDataSeries("Headers of series does not match query result headers")

        headers = list(self.headers or [])
        if not headers:
            if any(series.rows for series in self.all_data_series):
                raise StreamPipesUnsupportedDataSeries("Nonempty query result has no headers")
        elif headers[0] == "time":
            headers[0] = "timestamp"
        else:
            raise StreamPipesUnsupportedDataSeries(f"Unsupported headers {self.headers}")

        # Same layout as the server's dataset export: sorted tag columns after the data columns.
        tag_columns = sorted({tag for series in self.all_data_series for tag in series.tags or {}} - set(headers))
        rows = [
            row + [(series.tags or {}).get(tag) for tag in tag_columns]
            for series in self.all_data_series
            for row in series.rows
        ]
        return {"headers": headers + tag_columns, "rows": rows}

    total: StrictInt
    headers: list[StrictStr] | None
    all_data_series: list[DataSeries]
    query_status: Literal["OK", "TOO_MUCH_DATA"] = Field(alias="spQueryStatus")
    source_index: StrictInt
    for_id: str | None = None
    last_timestamp: StrictInt

    def to_pandas(self) -> pd.DataFrame:
        """Returns the data lake series in representation of a Pandas Dataframe.

        Returns
        -------
        df: pd.DataFrame
            Pandas df containing the query result
        """

        pandas_representation = self.convert_to_pandas_representation()

        df = pd.DataFrame(data=pandas_representation["rows"], columns=pandas_representation["headers"])

        return df

    @classmethod
    def from_pandas(
        cls,
        df: pd.DataFrame,
        source_index: int = 0,
        for_id: str | None = None,
        query_status: Literal["OK", "TOO_MUCH_DATA"] = "OK",
    ) -> "QueryResult":
        """Create a QueryResult object from a pandas DataFrame.

        Parameters
        ----------
        df : pd.DataFrame
            The DataFrame to convert into a QueryResult. Its first column must be `timestamp`,
            given as epoch milliseconds or pandas datetimes. Timezone-naive datetimes are treated as UTC.
        source_index : int, optional
            Source index of the query result (default is 0).
        for_id : str, optional
            Optional identifier for the query result.
        query_status : Literal["OK", "TOO_MUCH_DATA"], optional
            Query status to set in the QueryResult (default is "OK").

        Returns
        -------
        QueryResult
            A QueryResult object representing the DataFrame.
        """
        if df.empty:
            raise ValueError("Cannot create QueryResult from an empty DataFrame")
        if df.isna().any().any():
            raise ValueError("Cannot create QueryResult from a DataFrame with NaN values")

        headers = df.columns.to_list()
        if headers[0] != "timestamp":
            raise StreamPipesUnsupportedDataSeries(f"First column must be 'timestamp', got {headers[0]!r}")

        timestamps = df["timestamp"]
        # StreamPipes stores epoch milliseconds, but pandas datetimes cast to their own unit (often nanoseconds).
        if pd.api.types.is_datetime64_any_dtype(timestamps):
            timestamps = timestamps.dt.as_unit("ms")
        df["timestamp"] = timestamps.astype("int64")
        rows = df.astype(object).to_numpy().tolist()
        data_series = DataSeries(total=len(rows), headers=headers, rows=rows, tags=None)

        return cls(
            total=len(rows),
            headers=headers,
            all_data_series=[data_series],
            spQueryStatus=query_status,
            source_index=source_index,
            for_id=for_id,
            last_timestamp=int(df["timestamp"].max()),
        )
