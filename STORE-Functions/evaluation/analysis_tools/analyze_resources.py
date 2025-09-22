import math
import matplotlib.pyplot as plt
import numpy as np
import os
import pandas as pd
from matplotlib.ticker import FuncFormatter
from scipy import stats

RESULT_DIR = "results"


def k_formatter(x, pos):
    if 1000 <= abs(x) < 10000:
        return f"{x / 1000:.1f}k"
    elif abs(x) >= 10000:
        return f"{int(x / 1000)}k"
    return f"{int(x)}"


def plot_cpu_usage(csv_file, filter_fn=None, split_fn=None, x_axis=None, experiment_name=""):
    df = pd.read_csv(csv_file, parse_dates=["Time"])
    # some measurements are missing
    df = df.interpolate(method="linear").bfill().ffill()

    value_cols = [c for c in df.columns if c != "Time"]

    for col in value_cols:
        df[col] = df[col] * 1000  # convert to millicores
    # Apply custom filter if provided
    if filter_fn:
        df = filter_fn(df)

    executions = split_fn(df) if split_fn else {"execution_1": df}

    for exec_name, exec_df in executions.items():
        filename = f"{experiment_name}_{exec_name}_cpu"
        print(f"Plotting experiment {experiment_name} {exec_name}")
        plot_usage(
            exec_df,
            ylabel="CPU Usage (millicores)",
            output_file=os.path.join(RESULT_DIR, filename),
            x_axis=x_axis
        )

    averaged_df = compute_average_execution(executions.values())

    if not averaged_df.empty:
        print(f"Plotting experiment {experiment_name} averages")
        plot_usage(
            averaged_df,
            ylabel="Average CPU Usage (millicores)",
            output_file=os.path.join(RESULT_DIR, f"{experiment_name}_average_cpu"),
            x_axis=x_axis,
            print_summary=True
        )


def plot_usage(df, ylabel, output_file, x_axis=None, print_summary=False):
    df = df.copy()
    index_name = "timestamp"
    if x_axis and "min" in x_axis and "max" in x_axis:
        x_values = np.linspace(x_axis["min"], x_axis["max"], len(df))
        df.index = x_values
        df.index_name = "X"
        index_name = "X"
    else:
        df.index = np.arange(len(df))  # fallback

    value_cols = [c for c in df.columns if c != "Time"]
    df["sum"] = df[value_cols].sum(axis=1)
    plt.figure(figsize=(3, 3))
    plt.rcParams['axes.labelpad'] = 0
    ax = plt.gca()
    ax.tick_params(pad=1, direction="in")
    ax.margins(0)
    ax.xaxis.set_major_formatter(FuncFormatter(k_formatter))
    ax.yaxis.set_major_formatter(FuncFormatter(k_formatter))
    for col in value_cols:
        plt.plot(df.index, df[col], label=col)
    plt.plot(df.index, df["sum"], label="sum", linewidth=2)

    # plt.title(ylabel)
    plt.xlabel(x_axis["label"] if x_axis and "label" in x_axis else "X-Axis")
    plt.ylabel(ylabel)
    plt.legend()
    plt.grid(True)
    plt.tight_layout(pad=0)
    plt.savefig(output_file + ".png")
    df.to_csv(output_file + ".csv", index=True, index_label=index_name)
    # plt.show()
    summary_filename = f"{output_file}_summary.csv"
    result = summarize_series(df, "sum")
    if print_summary:
        print(result)
    df_result = result.to_frame(name="value").reset_index()
    df_result.columns = ["metric", "value"]
    df_result.to_csv(summary_filename, index=False)
    plt.close()


def plot_memory_usage(csv_file, filter_fn=None, split_fn=None, x_axis=None, experiment_name=""):
    df = pd.read_csv(csv_file, parse_dates=["Time"])

    def convert_to_mib(value):
        if value is None:
            return np.nan
        if isinstance(value, float) and math.isnan(value):
            return np.nan
        value = value.strip()
        if value.endswith("GiB"):
            return float(value.replace(" GiB", "")) * 1024
        elif value.endswith("MiB"):
            return float(value.replace(" MiB", ""))
        else:
            raise ValueError(f"Unrecognized memory unit in value: {value}")

    for col in df.columns:
        if col != "Time":
            df[col] = df[col].apply(convert_to_mib)

    df = df.interpolate(method="linear").bfill().ffill()

    if filter_fn:
        df = filter_fn(df)

    executions = split_fn(df) if split_fn else {"execution_1": df}

    for exec_name, exec_df in executions.items():
        filename = f"{experiment_name}_{exec_name}_memory"
        print(f"Plotting experiment {experiment_name} {exec_name}")
        plot_usage(
            exec_df,
            ylabel="Memory Usage (MiB)",
            output_file=os.path.join(RESULT_DIR, filename),
            x_axis=x_axis,

        )

    averaged_df = compute_average_execution(executions.values())

    if not averaged_df.empty:
        print(f"Plotting experiment {experiment_name} averages")
        plot_usage(
            averaged_df,
            ylabel="Average Memory Usage (MiB)",
            output_file=os.path.join(RESULT_DIR, f"{experiment_name}_average_memory"),
            x_axis=x_axis,
            print_summary=True
        )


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


def compute_average_execution(executions):
    if not executions:
        return pd.DataFrame()

    min_len = min(len(exec_df) for exec_df in executions)
    max_len = max(len(exec_df) for exec_df in executions)

    if min_len != max_len:
        print(
            f"Warning: Executions have different lengths (min={min_len}, max={max_len}). "
            f"Truncating to {min_len} rows."
        )

    truncated_results = [
        exec_df.iloc[:min_len].reset_index(drop=True)
        for exec_df in executions
    ]

    combined_df = pd.concat(truncated_results, axis=0, ignore_index=True)
    combined_df["row_index"] = combined_df.index % min_len

    averaged_df = (
        combined_df.groupby("row_index")
        .mean(numeric_only=True)
        .reset_index(drop=True)
    )

    # Preserve Time column if available
    if "Time" in truncated_results[0].columns:
        base_timestamps = truncated_results[0]["Time"].reset_index(drop=True)
        averaged_df.insert(0, "Time", base_timestamps)

    return averaged_df


# Example custom filter
def limit_offset_filter(df, limit=None, offset=0):
    return df.iloc[offset: offset + limit if limit else None]


def date_splitter(date_ranges):
    def split_fn(df):
        executions = {}
        for i, (start, end) in enumerate(date_ranges, start=1):
            mask = (df["Time"] >= pd.to_datetime(start)) & (df["Time"] <= pd.to_datetime(end))
            exec_name = f"execution_{i}"
            executions[exec_name] = df.loc[mask].copy()
        return executions

    return split_fn


def main():
    os.makedirs(RESULT_DIR, exist_ok=True)
    pd.set_option("display.float_format", lambda v: f"{v:.8f}")

    store_file()

    store_inc()

    retrieve_file()

    retrieve_inc()

    store_row()

    store_row_inc()

    retrieve_row()

    retrieve_row_inc()

    workflow()
    return


def retrieve_row_inc():
    x_axis = {
        "label": "Requests Size (KB)",
        "min": 1,
        "max": 10000
    }
    split_fn = date_splitter([
        ("2025-08-10 09:37:25.907729004", "2025-08-10 09:43:31.620375"),
        ("2025-08-10 09:44:37.085521973", "2025-08-10 09:50:45.323997070"),
        ("2025-08-10 09:51:58.417532959", "2025-08-10 09:58:01.325068115"),
        ("2025-08-10 09:59:17.321346924", "2025-08-10 10:05:23.843870117"),
        ("2025-08-10 10:07:08.397249023", "2025-08-10 10:13:09.877607910"),
    ])
    plot_cpu_usage("input/cpu_5x_retrieve_row_inc_store.csv", split_fn=split_fn, x_axis=x_axis,
                   experiment_name="retrieve_row_inc_store")
    plot_memory_usage("input/memory_5x_retrieve_row_inc_store.csv", split_fn=split_fn, x_axis=x_axis,
                      experiment_name="retrieve_row_inc_store")
    plot_cpu_usage("input/cpu_5x_retrieve_row_inc_func.csv", split_fn=split_fn, x_axis=x_axis,
                   experiment_name="retrieve_row_inc_func")
    plot_memory_usage("input/memory_5x_retrieve_row_inc_func.csv", split_fn=split_fn, x_axis=x_axis,
                      experiment_name="retrieve_row_inc_func")


def store_row_inc():
    x_axis = {
        "label": "Requests Size (KB)",
        "min": 1,
        "max": 10000
    }
    split_fn = date_splitter([
        ("2025-08-09 21:35:39.212336914", "2025-08-09 21:44:33.231156982"),
        ("2025-08-09 21:45:40.143427979", "2025-08-09 21:54:27.976914062"),
        ("2025-08-09 21:55:26.989512939", "2025-08-09 22:04:20.763991943"),
        ("2025-08-09 22:05:16.336577881", "2025-08-09 22:14:02.369829102"),
        ("2025-08-09 22:14:58.118410889", "2025-08-09 22:23:49.821977051"),
    ])
    plot_cpu_usage("input/cpu_5x_store_row_inc_store.csv", split_fn=split_fn, x_axis=x_axis,
                   experiment_name="store_row_inc_store")
    plot_memory_usage("input/memory_5x_store_row_inc_store.csv", split_fn=split_fn, x_axis=x_axis,
                      experiment_name="store_row_inc_store")
    plot_cpu_usage("input/cpu_5x_store_row_inc_func.csv", split_fn=split_fn, x_axis=x_axis,
                   experiment_name="store_row_inc_func")
    plot_memory_usage("input/memory_5x_store_row_inc_func.csv", split_fn=split_fn, x_axis=x_axis,
                      experiment_name="store_row_inc_func")


def retrieve_inc():
    x_axis = {
        "label": "Requests Size (KB)",
        "min": 1,
        "max": 100000
    }
    split_fn = date_splitter([
        ("2025-08-09 19:58:26.835172119", "2025-08-09 20:06:59.602000977"),
        ("2025-08-09 20:07:52.102488037", "2025-08-09 20:16:09.515449951"),
        ("2025-08-09 20:17:11.120075928", "2025-08-09 20:25:44.286445068"),
        ("2025-08-09 20:26:33.922969971", "2025-08-09 20:35:03.650528076"),
        ("2025-08-09 20:36:03.488277100", "2025-08-09 20:44:23.870191895"),
    ])
    plot_cpu_usage("input/cpu_5x_retrieve_inc_store.csv", split_fn=split_fn, x_axis=x_axis,
                   experiment_name="retrieve_inc_store")
    plot_memory_usage("input/memory_5x_retrieve_inc_store.csv", split_fn=split_fn, x_axis=x_axis,
                      experiment_name="retrieve_inc_store")
    plot_cpu_usage("input/cpu_5x_retrieve_inc_func.csv", split_fn=split_fn, x_axis=x_axis,
                   experiment_name="retrieve_inc_func")
    plot_memory_usage("input/memory_5x_retrieve_inc_func.csv", split_fn=split_fn, x_axis=x_axis,
                      experiment_name="retrieve_inc_func")


def store_inc():
    x_axis = {
        "label": "Requests Size (KB)",
        "min": 1,
        "max": 100000
    }
    split_fn = date_splitter([
        ("2025-08-09 17:57:09.338376953", "2025-08-09 18:09:41.148438965"),
        ("2025-08-09 18:10:46.531633057", "2025-08-09 18:22:58.015028076"),
        ("2025-08-09 18:24:08.486104004", "2025-08-09 18:36:32.962375977"),
        ("2025-08-09 18:55:15.920877930", "2025-08-09 19:07:39.080209961"),
        ("2025-08-09 19:11:01.764142090", "2025-08-09 19:23:24.025757080"),
    ])
    plot_cpu_usage("input/cpu_5x_store_inc_store.csv", split_fn=split_fn, x_axis=x_axis,
                   experiment_name="store_inc_store")
    plot_memory_usage("input/memory_5x_store_inc_store.csv", split_fn=split_fn, x_axis=x_axis,
                      experiment_name="store_inc_store")
    plot_cpu_usage("input/cpu_5x_store_inc_func.csv", split_fn=split_fn, x_axis=x_axis,
                   experiment_name="store_inc_func")
    plot_memory_usage("input/memory_5x_store_inc_func.csv", split_fn=split_fn, x_axis=x_axis,
                      experiment_name="store_inc_func")


def workflow():
    x_axis = {
        "label": "Requests Per Second (RPS)",
        "min": 1,
        "max": 100
    }
    split_fn = date_splitter([
        ("2025-08-01 20:23:27.807781006", "2025-08-01 20:32:46.530383057"),
        ("2025-08-01 20:34:40.117385986", "2025-08-01 20:44:22.764792969"),
        ("2025-08-01 20:48:01.813551025", "2025-08-01 20:57:27.161676025"),
        ("2025-08-01 20:59:16.714706055", "2025-08-01 21:08:32.629978027"),
        ("2025-08-01 21:10:43.130590088", "2025-08-01 21:20:05.330736084"),
    ])
    plot_cpu_usage("input/cpu_5x_workflow_store.csv", split_fn=split_fn, x_axis=x_axis,
                   experiment_name="workflow_store")
    plot_memory_usage("input/memory_5x_workflow_store.csv", split_fn=split_fn, x_axis=x_axis,
                      experiment_name="workflow_store")
    plot_cpu_usage("input/cpu_5x_workflow_func.csv", split_fn=split_fn, x_axis=x_axis,
                   experiment_name="workflow_func")
    plot_memory_usage("input/memory_5x_workflow_func.csv", split_fn=split_fn, x_axis=x_axis,
                      experiment_name="workflow_func")


def store_row():
    x_axis = {
        "label": "Requests Per Second (RPS)",
        "min": 1,
        "max": 500
    }
    split_fn = date_splitter([
        ("2025-08-01 18:39:28.866510986", "2025-08-01 18:49:05.885919922"),
        ("2025-08-01 18:50:43.550011963", "2025-08-01 19:00:16.993813965"),
        ("2025-08-01 19:01:54.575489014", "2025-08-01 19:11:32.735460938"),
        ("2025-08-01 19:13:13.769216064", "2025-08-01 19:22:53.948331055"),
        ("2025-08-01 19:24:28.257300049", "2025-08-01 19:33:51.438451904"),
    ])
    plot_cpu_usage("input/cpu_5x_store_row_store.csv", split_fn=split_fn, x_axis=x_axis,
                   experiment_name="store_row_store")
    plot_memory_usage("input/memory_5x_store_row_store.csv", split_fn=split_fn, x_axis=x_axis,
                      experiment_name="store_row_store")
    plot_cpu_usage("input/cpu_5x_store_row_func.csv", split_fn=split_fn, x_axis=x_axis,
                   experiment_name="store_row_func")
    plot_memory_usage("input/memory_5x_store_row_func.csv", split_fn=split_fn, x_axis=x_axis,
                      experiment_name="store_row_func")


def store_file():
    x_axis = {
        "label": "Requests Per Second (RPS)",
        "min": 1,
        "max": 100
    }
    split_fn = date_splitter([
        ("2025-08-01 16:59:02.324909912", "2025-08-01 17:08:58.887364014"),
        ("2025-08-01 17:10:27.038704102", "2025-08-01 17:20:13.000472900"),
        ("2025-08-01 17:21:53.949738037", "2025-08-01 17:31:39.602791016"),
        ("2025-08-01 17:39:54.099581055", "2025-08-01 17:49:34.929644043"),
        ("2025-08-01 17:52:43.318392090", "2025-08-01 18:02:24.420564941"),
    ])
    plot_cpu_usage("input/cpu_5x_store_store.csv", split_fn=split_fn, x_axis=x_axis,
                   experiment_name="store_store")
    plot_memory_usage("input/memory_5x_store_store.csv", split_fn=split_fn, x_axis=x_axis,
                      experiment_name="store_store")
    plot_cpu_usage("input/cpu_5x_store_func.csv", split_fn=split_fn, x_axis=x_axis,
                   experiment_name="store_func")
    plot_memory_usage("input/memory_5x_store_func.csv", split_fn=split_fn, x_axis=x_axis,
                      experiment_name="store_func")


def retrieve_row():
    x_axis = {
        "label": "Requests Per Second (RPS)",
        "min": 1,
        "max": 600
    }
    split_fn = date_splitter([
        ("2025-08-01 14:16:35.818291992", "2025-08-01 14:26:31.674823975"),
        ("2025-08-01 14:32:03.332802979", "2025-08-01 14:41:14.850542969"),
        ("2025-08-01 14:44:56.707079102", "2025-08-01 14:54:40.205537109"),
        ("2025-08-01 14:56:37.749962891", "2025-08-01 15:05:37.975718018"),
        ("2025-08-01 15:09:57.268379883", "2025-08-01 15:19:25.603173096"),
    ])
    plot_cpu_usage("input/cpu_5x_retrieve_row_store.csv", split_fn=split_fn, x_axis=x_axis,
                   experiment_name="retrieve_row_store")
    plot_memory_usage("input/memory_5x_retrieve_row_store.csv", split_fn=split_fn, x_axis=x_axis,
                      experiment_name="retrieve_row_store")
    plot_cpu_usage("input/cpu_5x_retrieve_row_func.csv", split_fn=split_fn, x_axis=x_axis,
                   experiment_name="retrieve_row_func")
    plot_memory_usage("input/memory_5x_retrieve_row_func.csv", split_fn=split_fn, x_axis=x_axis,
                      experiment_name="retrieve_row_func")


def retrieve_file():
    x_axis = {
        "label": "Requests Per Second (RPS)",
        "min": 1,
        "max": 500
    }
    split_fn = date_splitter([
        ("2025-07-31 18:27:52.543775879", "2025-07-31 18:37:14.963312012"),
        ("2025-07-31 18:45:23.303357910", "2025-07-31 18:55:03.399634033"),
        ("2025-07-31 18:57:35.573468018", "2025-07-31 19:07:10.319263916"),
        ("2025-07-31 19:10:25.336867920", "2025-07-31 19:20:11.397168945"),
        ("2025-07-31 19:21:34.299979004", "2025-07-31 19:31:12.591427979"),
    ])
    plot_cpu_usage("input/cpu_5x_retrieve_store.csv", split_fn=split_fn, x_axis=x_axis,
                   experiment_name="retrieve_store")
    plot_memory_usage("input/memory_5x_retrieve_store.csv", split_fn=split_fn, x_axis=x_axis,
                      experiment_name="retrieve_store")
    plot_cpu_usage("input/cpu_5x_retrieve_func.csv", split_fn=split_fn, x_axis=x_axis, experiment_name="retrieve_func")
    plot_memory_usage("input/memory_5x_retrieve_func.csv", split_fn=split_fn, x_axis=x_axis,
                      experiment_name="retrieve_func")


if __name__ == "__main__":
    main()
