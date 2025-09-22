import matplotlib.pyplot as plt
import numpy as np
import os
import pandas as pd
from collections import defaultdict
from matplotlib.ticker import FuncFormatter
from scipy import stats

RESULT_DIR = "results"

PARENT_MATCHER = lambda span: span["serviceName"] == "activator-service"

MATCH_GROUPS_RETRIEVE = {
    "retrieve-function": lambda span: span["serviceName"] == "retrieve-function",
    "store-service": lambda span: span["serviceName"] == "store-service",
    "minio.download": lambda span: span["operationName"] == "minio.download"
}

MATCH_GROUPS_RETRIEVE_ROW = {
    "retrieve-row-function": lambda span: span["serviceName"] == "retrieve-row-function",
    "store-service": lambda span: span["serviceName"] == "store-service",
    "cassandra.get": lambda span: span["operationName"] == "cassandra.get"
}

MATCH_GROUPS_WORKFLOW = {
    "functions": lambda span: span["serviceName"] == "01_validate-cart"
                              or span["serviceName"] == "02_apply-updates"
                              or span["serviceName"] == "03_record-analytics"
                              or span["serviceName"] == "04_enrich-cart",
    "store-service": lambda span: span["serviceName"] == "store-service",
    "storage": lambda span: span["operationName"] == "cassandra.get"
                            or span["operationName"] == "minio.download"
                            or span["operationName"] == "minio.upload"
                            or span["operationName"] == "cassandra.save"
}

MATCH_GROUPS_STORE = {
    "store-function": lambda span: span["serviceName"] == "store-function",
    "store-service": lambda span: span["serviceName"] == "store-service",
    "minio.upload": lambda span: span["operationName"] == "minio.upload"
}

MATCH_GROUPS_STORE_ROW = {
    "store-row-function": lambda span: span["serviceName"] == "store-row-function",
    "store-service": lambda span: span["serviceName"] == "store-service",
    "cassandra.save": lambda span: span["operationName"] == "cassandra.save"
}


def time_range_filter(start_time=None, end_time=None, limit=None, offset=0):
    """Convenience filter that slices DataFrame by time range and optional limit/offset."""

    def _filter(df):
        if start_time:
            df = df[df["startTime"] >= start_time]
        if end_time:
            df = df[df["startTime"] <= end_time]
        if offset or limit:
            df = df.iloc[offset: offset + limit if limit else None]
        return df

    return _filter


def and_filters(*filters):
    def _and_filter(df):
        for f in filters:
            if f:
                df = f(df)
        return df

    return _and_filter


def or_filters(*filters):
    def _or_filter(df):
        if not filters:
            return df
        filtered_results = [f(df) for f in filters if f]
        if not filtered_results:
            return df
        return pd.concat(filtered_results).drop_duplicates().sort_index()

    return _or_filter


def k_formatter(x, pos):
    if 1000 <= abs(x) < 10000:
        return f"{x / 1000:.1f}k"
    elif abs(x) >= 10000:
        return f"{int(x / 1000)}k"
    return f"{int(x)}"


def every_nth_service_filter(service_name, n=10):
    """Take every nth row for a given service while keeping all other services."""

    def _filter(df):
        service_rows = df[df["serviceName"] == service_name].iloc[::n]
        other_rows = df[df["serviceName"] != service_name]
        return pd.concat([service_rows, other_rows]).sort_index()

    return _filter


def every_nth_trace_filter(n=10):
    """Sample every nth trace (by traceID) and keep all spans for those traces."""

    def _filter(df):
        # Deduplicate traceIDs and sample every nth
        sampled_trace_ids = df["traceID"].drop_duplicates().iloc[::n]
        return df[df["traceID"].isin(sampled_trace_ids)]

    return _filter


def load_data(filename, filter_fn=None):
    df = pd.read_csv(filename, parse_dates=["startTime"])
    return filter_fn(df) if filter_fn else df


def build_tree(spans_df):
    by_id = {row["spanID"]: row for _, row in spans_df.iterrows()}
    children = defaultdict(list)
    for _, row in spans_df.iterrows():
        parent = row.get("parentSpanID")
        if pd.notna(parent):
            children[parent].append(row["spanID"])
    return by_id, children


def walk_first_match_for_group(span_id, by_id, children, matcher, matched_set):
    span = by_id[span_id]

    if matcher(span):
        matched_set.append(span["duration"])
        return  # skip children to avoid double counting

    for child_id in children.get(span_id, []):
        walk_first_match_for_group(child_id, by_id, children, matcher, matched_set)


def process_trace(spans, parent_matcher, match_groups):
    by_id, children = build_tree(spans)
    result = {
        "timestamp": spans["startTime"].min()
    }

    # Find root span(s) to start traversal
    root_ids = spans[pd.isna(spans["parentSpanID"])]["spanID"].tolist()
    if not root_ids:
        root_ids = [spans.iloc[0]["spanID"]]

    parent_matched = []
    for root_id in root_ids:
        walk_first_match_for_group(root_id, by_id, children, parent_matcher, parent_matched)

    if not parent_matched:
        print(f"Skipping trace {spans.iloc[0]['traceID']} – no parent span matched")
        return None

    result["overall"] = sum(parent_matched)

    for label, matcher in match_groups.items():
        matched = []
        for root_id in root_ids:
            walk_first_match_for_group(root_id, by_id, children, matcher, matched)

        if not matched:
            print(f"Skipping trace {spans.iloc[0]['traceID']} – no match for group '{label}'")
            return None

        result[label] = sum(matched)

    return result


def plot_trace_breakdown(df, match_groups, x_axis=None, experiment_name="", execution_name=""):
    df = df.copy()
    df.set_index("timestamp", inplace=True)
    index_name = "timestamp"
    if x_axis and "linear" in x_axis:
        index_name = "X"
        df.index = np.linspace(x_axis["min"], x_axis["max"], len(df))
    df.fillna(0, inplace=True)

    group_labels = ["overall"] + list(match_groups.keys())
    stack_order = list(reversed(group_labels))
    df_stacked = transform_for_stack(df, stack_order)
    _, ax = plt.subplots(figsize=(3, 3))
    df_stacked = df_stacked.rename(columns={"overall": "remainder"})
    stack_order = [label if label != "overall" else "remainder" for label in stack_order]
    df_stacked[stack_order].plot.area(ax=ax, stacked=True, alpha=0.6, legend=False)
    df["overall"].plot(ax=ax, label="overall", color="black", linewidth=2)
    plt.rcParams['axes.labelpad'] = 0
    ax = plt.gca()
    ax.tick_params(pad=1, direction="in")
    ax.margins(0)
    plt.gca().xaxis.set_major_formatter(FuncFormatter(k_formatter))
    plt.gca().yaxis.set_major_formatter(FuncFormatter(k_formatter))
    # plt.title("Trace Duration Breakdown")
    plt.xlabel(x_axis["label"] if x_axis and "label" in x_axis else "Timestamp")
    #    plt.xlabel(None)
    plt.ylabel("Duration (ms)")
    #    plt.ylabel(None)
    plt.legend()
    plt.grid(True)
    if x_axis and "min" in x_axis and "max" in x_axis and "linear" not in x_axis:
        tick_positions = pd.date_range(
            start=df.index.min(),
            end=df.index.max(),
            periods=5
        )
        tick_labels = np.linspace(x_axis["min"], x_axis["max"], num=5).astype(int)
        ax.set_xticks(tick_positions)
        ax.set_xticklabels(tick_labels, rotation=0, ha='center')
    plt.tight_layout(pad=0)
    filename_out = f"{experiment_name}_{execution_name}_stacked.png"
    plt.savefig(os.path.join(RESULT_DIR, filename_out))
    df_export = df_stacked.copy()
    df_export["overall"] = df["overall"]
    csv_filename = f"{experiment_name}_{execution_name}_stacked.csv"
    df_export.to_csv(os.path.join(RESULT_DIR, csv_filename), index=True, index_label=index_name)
    # plt.show()
    plt.close()


def plot_store_service_only(df, x_axis=None, experiment_name="", execution_name=""):
    df = df.copy()
    df.set_index("timestamp", inplace=True)
    index_name = "timestamp"
    print(f"Min timestamp value: {df.index.min()}")
    print(f"Max timestamp value: {df.index.max()}")
    if x_axis and "linear" in x_axis:
        index_name = "X"
        df.index = np.linspace(x_axis["min"], x_axis["max"], len(df))
        df.index.name = "X"
    df.fillna(0, inplace=True)

    if "store-service" in df.columns:
        plt.figure(figsize=(3, 3))
        plt.rcParams['axes.labelpad'] = 0
        ax = plt.gca()
        ax.tick_params(pad=1, direction="in")
        ax.margins(0)
        df["store-service"].plot(label="store-service", color="black", linewidth=2)
        plt.gca().xaxis.set_major_formatter(FuncFormatter(k_formatter))
        plt.gca().yaxis.set_major_formatter(FuncFormatter(k_formatter))
        # plt.title("Store-Service Duration")
        plt.xlabel(x_axis["label"] if x_axis and "label" in x_axis else "Timestamp")
        # plt.xlabel(None)
        plt.ylabel("Duration (ms)")
        # plt.ylabel(None)
        # plt.legend()
        plt.grid(True)
        if x_axis and "min" in x_axis and "max" in x_axis and "linear" not in x_axis:
            tick_positions = pd.date_range(
                start=df.index.min(),
                end=df.index.max(),
                periods=5
            )
            tick_labels = np.linspace(x_axis["min"], x_axis["max"], num=5).astype(int)
            ax.set_xticks(tick_positions)
            ax.set_xticklabels(tick_labels, rotation=0, ha='center')
        plt.tight_layout(pad=0)
        filename_out = f"{experiment_name}_{execution_name}_absolute.png"
        plt.savefig(os.path.join(RESULT_DIR, filename_out))
        csv_filename = f"{experiment_name}_{execution_name}_absolute.csv"
        summary_filename = f"{experiment_name}_{execution_name}_absolute_summary.csv"
        result = summarize_series(df, "store-service")
        print(result)
        df_result = result.to_frame(name="value").reset_index()
        df_result.columns = ["metric", "value"]
        df_result.to_csv(os.path.join(RESULT_DIR, summary_filename), index=False)

        df["store-service"].to_csv(os.path.join(RESULT_DIR, csv_filename), index=True, index_label=index_name)
        # plt.show()
        plt.close()

    if "relative_overhead" in df.columns:
        relative_duration = df["relative_overhead"]
    elif "store-service" in df.columns and "overall" in df.columns:
        relative_duration = (df["store-service"] / df["overall"]) * 100
    else:
        relative_duration = None

    if relative_duration is not None:
        plt.figure(figsize=(3, 3))
        plt.rcParams['axes.labelpad'] = 0
        ax = plt.gca()
        ax.tick_params(pad=1, direction="in")
        ax.margins(0)
        relative_duration.plot(label="store-service relative duration", color="black", linewidth=2)
        plt.gca().xaxis.set_major_formatter(FuncFormatter(k_formatter))
        plt.gca().yaxis.set_major_formatter(FuncFormatter(k_formatter))
        # plt.title("Store-Service Relative Duration")
        plt.xlabel(x_axis["label"] if x_axis and "label" in x_axis else "Timestamp")
        # plt.xlabel(None)
        plt.ylabel("Overhead (%)")
        # plt.ylabel(None)
        # plt.legend()
        plt.grid(True)
        if x_axis and "min" in x_axis and "max" in x_axis and "linear" not in x_axis:
            tick_positions = pd.date_range(
                start=relative_duration.index.min(),
                end=relative_duration.index.max(),
                periods=5
            )
            tick_labels = np.linspace(x_axis["min"], x_axis["max"], num=5).astype(int)
            ax.set_xticks(tick_positions)
            ax.set_xticklabels(tick_labels, rotation=0, ha='center')
        plt.tight_layout(pad=0)
        filename_out = f"{experiment_name}_{execution_name}_relative.png"
        plt.savefig(os.path.join(RESULT_DIR, filename_out))
        csv_filename = f"{experiment_name}_{execution_name}_relative.csv"
        summary_filename = f"{experiment_name}_{execution_name}_relative_summary.csv"
        result = summarize_series(df, "relative_overhead")
        print(result)
        df_result = result.to_frame(name="value").reset_index()
        df_result.columns = ["metric", "value"]
        df_result.to_csv(os.path.join(RESULT_DIR, summary_filename), index=False)
        relative_duration.to_csv(os.path.join(RESULT_DIR, csv_filename), index=True, index_label=index_name)
        # plt.show()
        plt.close()


def summarize_series(df: pd.DataFrame, y_col: str) -> pd.Series:
    data = df.dropna(subset=[y_col])
    x = data.index
    if np.issubdtype(x.dtype, np.datetime64):
        x = x.astype(np.int64) / 1e9
    y = data[y_col].values
    mean_val = y.mean()
    std_val = y.std(ddof=1)
    cv = std_val / mean_val * 100 if mean_val != 0 else np.nan
    min_val = y.min()
    max_val = y.max()
    rel_change = (max_val - min_val) / mean_val * 100 if mean_val != 0 else np.nan
    mask_lin = np.isfinite(x) & np.isfinite(y)
    if mask_lin.sum() >= 2:
        slope, _, r_value, p_value, _ = stats.linregress(x[mask_lin], y[mask_lin])
    else:
        slope = r_value = p_value = np.nan

    with np.errstate(divide='ignore', invalid='ignore'):
        y_over_x = y / x
    mask_norm = np.isfinite(x) & np.isfinite(y_over_x) & (x != 0)
    if mask_norm.sum() >= 2:
        n_slope, _, n_r, n_p, _ = stats.linregress(x[mask_norm], y_over_x[mask_norm])
    else:
        n_slope = n_r = n_p = np.nan

    if slope > 0:
        p_one_sided = p_value / 2.0
    else:
        p_one_sided = 1 - p_value / 2.0

    if n_slope > 0:
        n_p_one_sided = n_p / 2.0
    else:
        n_p_one_sided = 1 - n_p / 2.0

    return pd.Series({
        "mean": mean_val,
        "std": std_val,
        "cv_percent": cv,
        "min": min_val,
        "max": max_val,
        "relative_change_percent": rel_change,
        "slope": slope,
        "r_squared": (r_value ** 2) if np.isfinite(r_value) else np.nan,
        "p_value": p_value,
        "p_value_one_sided": p_one_sided,
        "normalized_slope": n_slope,
        "normalized_r_squared": (n_r ** 2) if np.isfinite(n_r) else np.nan,
        "normalized_p_value": n_p,
        "normalized_p_value_one_sided": n_p_one_sided,
    })


def transform_for_stack(df, stack_order):
    df_out = df.copy()
    for i in range(1, len(stack_order)):
        lower = stack_order[i - 1]
        upper = stack_order[i]
        df_out[upper] = df[upper] - df[lower]
        df_out[upper] = df_out[upper].clip(lower=0)  # avoid negatives
    return df_out


def plot_stacked_trace(filename, parent_matcher, match_groups, filter_fn=None, x_axis=None, splitter_fn=None,
                       experiment_name=""):
    df = load_data(filename, filter_fn)
    records = []

    for _, spans in df.groupby("traceID"):
        result = process_trace(spans, parent_matcher, match_groups)
        if result:
            records.append(result)

    if not records:
        print("No matching traces found.")
        return None

    processed_df = pd.DataFrame(records).sort_values("timestamp")

    if splitter_fn:
        executions = splitter_fn(processed_df)
    else:
        executions = {"execution_1": processed_df}

    all_execution_results = []

    for exec_name, exec_df in executions.items():
        exec_df = exec_df.reset_index(drop=True)
        all_execution_results.append(exec_df)
        print(f"Plotting execution: {exec_name}")
        plot_trace_breakdown(exec_df, match_groups, x_axis=x_axis, experiment_name=experiment_name,
                             execution_name=exec_name)
        group_labels = ["overall"] + list(match_groups.keys())
        stack_order = list(reversed(group_labels))
        df_stacked = transform_for_stack(exec_df, stack_order)
        df_stacked["relative_overhead"] = df_stacked["store-service"] / exec_df["overall"] * 100
        plot_store_service_only(df_stacked, x_axis, experiment_name=experiment_name, execution_name=exec_name)
    averaged_df = None
    if len(all_execution_results) > 1:
        min_len = min(len(exec_df) for exec_df in all_execution_results)
        max_len = max(len(exec_df) for exec_df in all_execution_results)

        if min_len != max_len:
            print(
                f"Warning: Executions have different lengths (min={min_len}, max={max_len}). Truncating to {min_len} rows.")

        truncated_results = [exec_df.iloc[:min_len].reset_index(drop=True) for exec_df in all_execution_results]
        stacked_results = []
        for exec_df in truncated_results:
            group_labels = ["overall"] + list(match_groups.keys())
            stack_order = list(reversed(group_labels))
            df_stacked = transform_for_stack(exec_df, stack_order)
            df_stacked["relative_overhead"] = df_stacked["store-service"] / exec_df["overall"] * 100
            stacked_results.append(df_stacked)

        base_timestamps = stacked_results[0]["timestamp"].reset_index(drop=True)

        combined_df = pd.concat(stacked_results, axis=0, ignore_index=True)
        combined_df["row_index"] = combined_df.index % min_len

        averaged_df = combined_df.groupby("row_index").mean(numeric_only=True).reset_index(drop=True)
        averaged_df.insert(0, "timestamp", base_timestamps)

        if not averaged_df.empty:
            print("Plotting averaged execution data.")
            plot_store_service_only(averaged_df, x_axis=x_axis, experiment_name=experiment_name,
                                    execution_name="averaged")
    return {
        "executions": all_execution_results,
        "average": averaged_df
    }


def plot_service_overhead_boxplot(
        filename,
        parent_matcher,
        match_groups,
        base_col,
        service_col="store-service",
        filter_fn=None
):
    df = load_data(filename, filter_fn)
    records = []

    for _, spans in df.groupby("traceID"):
        result = process_trace(spans, parent_matcher, match_groups)
        if result:
            records.append(result)

    if not records:
        print("No matching traces found for boxplot.")
        return

    result_df = pd.DataFrame(records).sort_values("timestamp")
    result_df["overhead"] = result_df[service_col] - result_df[base_col]
    result_df["overhead"] = result_df["overhead"].clip(lower=0)

    result_df["relative_overhead"] = (
            (result_df["overhead"] / result_df["overall"]) * 100
    ).clip(lower=0)

    plt.figure(figsize=(8, 6))
    plt.boxplot(result_df["relative_overhead"], vert=True, patch_artist=True, showfliers=True)
    plt.ylabel("Overhead (% of Overall)")
    plt.title(f"Distribution of {service_col} Relative Overhead")
    plt.xticks([1], [f"{service_col} Overhead %"])
    plt.tight_layout(pad=0)
    plt.savefig(f"{service_col}_relative_overhead_boxplot.png")
    # plt.show()
    plt.close()


def splitter_by_gaps(df, num_splits=4):
    if "timestamp" not in df.columns:
        raise ValueError("DataFrame must have a 'startTime' column.")

    df_sorted = df.sort_values("timestamp").reset_index(drop=True)
    gaps = df_sorted["timestamp"].diff().dt.total_seconds().fillna(0)
    split_indices = gaps.nlargest(num_splits).index.tolist()
    split_indices.sort()

    boundaries = [0] + split_indices + [len(df_sorted)]
    executions = {}
    for i in range(len(boundaries) - 1):
        start_idx = boundaries[i]
        end_idx = boundaries[i + 1]
        executions[f"execution_{i + 1}"] = df_sorted.iloc[start_idx:end_idx]

    return executions


def main():
    os.makedirs(RESULT_DIR, exist_ok=True)
    pd.set_option("display.float_format", lambda v: f"{v:.8f}")

    # --- Store File ---

    store()

    # --- Store File Size ---

    store_inc()

    # --- Retrieve ---

    retrieve_file()

    # --- Retrieve File Size ---

    retrieve_inc()

    # --- Store Row ---

    store_row()

    # --- Store Row File Size ---

    store_row_inc()

    # --- Retrieve Row ---

    retrieve_row()

    # --- Retrieve Row File Size ---

    retrieve_row_inc()

    # --- Workflow ---

    workflow()
    return


def retrieve_row_inc():
    filter_fn = and_filters(
        time_range_filter(
            start_time=pd.to_datetime("2025-08-10T09:34:00"),
            end_time=pd.to_datetime("2025-08-24T21:49:30"),
            limit=1000000,
            offset=0
        ),
        every_nth_trace_filter(5)
    )
    splitter_fn = splitter_by_gaps
    plot_stacked_trace(
        filename="input/traces_5x_retrieve_row_function_inc.csv",
        parent_matcher=PARENT_MATCHER,
        match_groups=MATCH_GROUPS_RETRIEVE_ROW,
        filter_fn=filter_fn,
        x_axis={
            "label": "Requests Size (KB)",
            "min": 1,
            "max": 10000,
            "linear": True
        },
        experiment_name="retrieve_row_inc",
        splitter_fn=splitter_fn
    )


def store_row_inc():
    filter_fn = and_filters(
        time_range_filter(
            start_time=pd.to_datetime("2025-08-09T21:34:00"),
            end_time=pd.to_datetime("2025-08-24T21:49:30"),
            limit=1000000,
            offset=0
        ),
        every_nth_trace_filter(5)
    )
    splitter_fn = splitter_by_gaps
    plot_stacked_trace(
        filename="input/traces_5x_store_row_function_inc.csv",
        parent_matcher=PARENT_MATCHER,
        match_groups=MATCH_GROUPS_STORE_ROW,
        filter_fn=filter_fn,
        x_axis={
            "label": "Requests Size (KB)",
            "min": 1,
            "max": 10000,
            "linear": True
        },
        experiment_name="store_row_inc",
        splitter_fn=splitter_fn

    )


def retrieve_inc():
    filter_fn = and_filters(
        time_range_filter(
            start_time=pd.to_datetime("2025-08-09T19:58:00"),
            end_time=pd.to_datetime("2025-08-24T21:49:30"),
            limit=1000000,
            offset=0
        ),
        every_nth_trace_filter(3)
    )
    splitter_fn = splitter_by_gaps
    plot_stacked_trace(
        filename="input/traces_5x_retrieve_function_inc.csv",
        parent_matcher=PARENT_MATCHER,
        match_groups=MATCH_GROUPS_RETRIEVE,
        filter_fn=filter_fn,
        x_axis={
            "label": "Requests Size (KB)",
            "min": 1,
            "max": 100000,
            "linear": True
        },
        experiment_name="retrieve_inc",
        splitter_fn=splitter_fn

    )


def store_inc():
    filter_fn = and_filters(
        time_range_filter(
            start_time=pd.to_datetime("2025-08-09T17:56:00"),
            end_time=pd.to_datetime("2025-08-24T21:49:30"),
            limit=1000000,
            offset=0
        )
    )
    splitter_fn = splitter_by_gaps
    plot_stacked_trace(
        filename="input/traces_5x_store_function_inc.csv",
        parent_matcher=PARENT_MATCHER,
        match_groups=MATCH_GROUPS_STORE,
        filter_fn=filter_fn,
        x_axis={
            "label": "Requests Size (KB)",
            "min": 1,
            "max": 100000,
            "linear": True
        },
        experiment_name="store_inc",
        splitter_fn=splitter_fn

    )


def workflow():
    filter_fn = and_filters(
        time_range_filter(
            start_time=pd.to_datetime("2025-08-01 20:21:00"),
            end_time=pd.to_datetime("2025-08-24T21:49:30"),
            limit=1000000,
            offset=0
        ),
        every_nth_trace_filter(3)
    )
    splitter_fn = splitter_by_gaps
    plot_stacked_trace(
        filename="input/traces_5x_workflow.csv",
        parent_matcher=PARENT_MATCHER,
        match_groups=MATCH_GROUPS_WORKFLOW,
        filter_fn=filter_fn,
        x_axis={
            "label": "Requests Per Second (RPS)",
            "min": 1,
            "max": 100
        },
        experiment_name="workflow",
        splitter_fn=splitter_fn

    )
    # plot_service_overhead_boxplot(
    #     filename="traces_workflow.csv",
    #     parent_matcher=PARENT_MATCHER,
    #     match_groups=MATCH_GROUPS_WORKFLOW,
    #     base_col="storage",
    #     filter_fn=filter_fn
    # )


def store_row():
    splitter_fn = splitter_by_gaps
    filter_fn = and_filters(
        time_range_filter(
            start_time=pd.to_datetime("2025-08-01T18:37:00"),
            end_time=pd.to_datetime("2025-08-25T12:44:15"),
            limit=1000000,
            offset=0
        ),
        lambda df: df[df["duration"] < 600],  # remove network failures
        every_nth_trace_filter(n=15)
    )
    plot_stacked_trace(
        filename="input/traces_5x_store_row_function.csv",
        parent_matcher=PARENT_MATCHER,
        match_groups=MATCH_GROUPS_STORE_ROW,
        filter_fn=filter_fn,
        x_axis={
            "label": "Requests Per Second (RPS)",
            "min": 1,
            "max": 500
        },
        splitter_fn=splitter_fn,
        experiment_name="store-row"
    )
    # plot_service_overhead_boxplot(
    #     filename="traces_store_row.csv",
    #     parent_matcher=PARENT_MATCHER,
    #     match_groups=MATCH_GROUPS_STORE_ROW,
    #     base_col="cassandra.save",
    #     filter_fn=filter_fn
    # )


def store():
    # --- Store ---
    filter_fn = time_range_filter(
        start_time=pd.to_datetime("2025-08-01T16:52:00"),
        end_time=pd.to_datetime("2025-08-25T09:35:00"),
        limit=1000000,
        offset=0
    )
    splitter_fn = splitter_by_gaps
    plot_stacked_trace(
        filename="input/traces_5x_store_function.csv",
        parent_matcher=PARENT_MATCHER,
        match_groups=MATCH_GROUPS_STORE,
        filter_fn=filter_fn,
        x_axis={
            "label": "Requests Per Second (RPS)",
            "min": 1,
            "max": 100
        },
        splitter_fn=splitter_fn,
        experiment_name="store-file"
    )
    # plot_service_overhead_boxplot(
    #     filename="traces_store_function.csv",
    #     parent_matcher=PARENT_MATCHER,
    #     match_groups=MATCH_GROUPS_STORE,
    #     base_col="minio.upload",
    #     filter_fn=filter_fn
    # )


def retrieve_file():
    filter_fn = and_filters(
        time_range_filter(
            start_time=pd.to_datetime("2025-07-31T18:27:00"),
            end_time=pd.to_datetime("2025-08-30T20:07:30"),
            limit=1000000,
            offset=0
        ),
        every_nth_trace_filter(n=15)
    )
    splitter_fn = splitter_by_gaps
    plot_stacked_trace(
        filename="input/traces_5x_retrieve_function.csv",
        parent_matcher=PARENT_MATCHER,
        match_groups=MATCH_GROUPS_RETRIEVE,
        filter_fn=filter_fn,
        x_axis={
            "label": "Requests Per Second (RPS)",
            "min": 1,
            "max": 500
        },
        splitter_fn=splitter_fn,
        experiment_name="retrieve-file"
    )
    # plot_service_overhead_boxplot(
    #     filename="traces_5x_retrieve_function.csv",
    #     parent_matcher=PARENT_MATCHER,
    #     match_groups=MATCH_GROUPS_RETRIEVE,
    #     base_col="minio.download",
    #     filter_fn=filter_fn
    # )


def retrieve_row():
    splitter_fn = splitter_by_gaps
    filter_fn = and_filters(
        time_range_filter(
            start_time=pd.to_datetime("2025-08-01T14:10:00"),
            end_time=pd.to_datetime("2025-08-30T19:20:30"),
            limit=1000000,
            offset=0
        ),
        lambda df: df[df["duration"] < 600],  # remove network failures
        every_nth_trace_filter(n=18)
    )
    plot_stacked_trace(
        filename="input/traces_5x_retrieve_row_function.csv",
        parent_matcher=PARENT_MATCHER,
        match_groups=MATCH_GROUPS_RETRIEVE_ROW,
        filter_fn=filter_fn,
        splitter_fn=splitter_fn,
        experiment_name="retrieve-row",
        x_axis={
            "label": "Requests Per Second (RPS)",
            "min": 1,
            "max": 600
        }
    )
    # plot_service_overhead_boxplot(
    #     filename="traces_retrieve_row2.csv",
    #     parent_matcher=PARENT_MATCHER,
    #     match_groups=MATCH_GROUPS_RETRIEVE_ROW,
    #     base_col="cassandra.get",
    #     filter_fn=filter_fn
    # )


if __name__ == "__main__":
    main()
