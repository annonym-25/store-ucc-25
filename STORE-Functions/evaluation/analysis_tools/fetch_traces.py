import pandas as pd
import requests

JAEGER_HOST = "jaeger.local"
SERVICE_NAME = "activator-service"
LIMIT = 3100

START_TIME = "2025-07-16T00:00:00Z"
END_TIME = "2025-07-17T00:00:00Z"


def to_micros(dt_str):
    dt = pd.to_datetime(dt_str)
    return int(dt.timestamp() * 1000000)


def fetch_traces(host, service, limit, start, end):
    url = (
        f"https://{host}/api/traces"
        f"?service={service}"
        f"&limit={limit}"
        # f"&start={start}"
        # f"&end={end}"
    )
    response = requests.get(url, verify=False)
    response.raise_for_status()
    # print(response.json())
    return response.json()["data"]


def extract_spans(traces):
    spans = []
    for trace in traces:
        process_map = trace.get("processes", {})
        for span in trace["spans"]:
            process_id = span.get("processID")
            service_name = process_map.get(process_id, {}).get("serviceName", "unknown")

            # Extract parentSpanID from 'CHILD_OF' reference if it exists
            parent_span_id = None
            for ref in span.get("references", []):
                if ref.get("refType") == "CHILD_OF":
                    parent_span_id = ref.get("spanID")
                    break

            spans.append({
                "traceID": span["traceID"],
                "spanID": span["spanID"],
                "parentSpanID": parent_span_id,
                "operationName": span["operationName"],
                "startTime": int(span["startTime"]) / 1000,
                "duration": int(span["duration"]) / 1000,
                "serviceName": service_name,
            })
    df = pd.DataFrame(spans)
    df["startTime"] = pd.to_datetime(df["startTime"], unit='ms')
    df.sort_values("startTime", inplace=True)
    return df


def main():
    print(f"Fetching traces from Jaeger service: {SERVICE_NAME}")
    start = to_micros(START_TIME)
    end = to_micros(END_TIME)
    traces = fetch_traces(JAEGER_HOST, SERVICE_NAME, LIMIT, start, end)
    df = extract_spans(traces)
    df.to_csv("input/traces.csv", index=False)
    print(f"Saved {len(df)} spans to traces.csv")


if __name__ == "__main__":
    main()
