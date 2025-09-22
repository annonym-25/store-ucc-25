import os

import matplotlib.pyplot as plt
import numpy as np
import pandas as pd
from matplotlib.patches import Patch

RESULT_DIR = "results"
# Example data for 7 use cases, each with 2 implementations
use_cases = [
    r'$\text{Storing Files}$',
    r'$\text{Retrieving Files}$',
    r'$\text{Storing Tabular Data}$',
    r'$\text{Retrieving Tabular Data}$',
    r'$\text{Sequential Workflow}$',
    r'$\text{Counter Workflow}$',
    r'$\text{Shopping Cart Workflow}$'
]

# Example LoC numbers (rows = use cases, cols = implementations)
# Each entry is [Provisioning, Config, Business Logic]
impl1 = np.array([
    [18, 5, 15],
    [18, 5, 16],
    [43, 5, 12],
    [43, 5, 15],
    [61, 10, 68],
    [61, 10, 16],
    [61, 10, 105],
])

impl2 = np.array([
    [19, 5, 15],
    [19, 5, 16],
    [24, 5, 12],
    [24, 5, 15],
    [43, 10, 68],
    [43, 10, 16],
    [43, 10, 105],
])

impl3 = np.array([
    [0, 0, 10],
    [0, 0, 8],
    [0, 0, 11],
    [0, 0, 10],
    [0, 0, 42],
    [0, 0, 15],
    [0, 0, 56],
])

impls = [impl1, impl2, impl3]
impl_names = ["Terraform", "Pulumi", "STORE"]
impl_hatches = ['///', '\\\\\\', 'xx']  # different hatch per implementation

records = []
for i, uc in enumerate(use_cases):
    row = {"Use Case": uc}
    for impl, impl_name in zip(impls, impl_names):
        if i < impl.shape[0]:  # avoid index error if fewer rows
            row[f"{impl_name}_Provisioning"] = impl[i, 0]
            row[f"{impl_name}_Config"] = impl[i, 1]
            row[f"{impl_name}_BusinessLogic"] = impl[i, 2]
    records.append(row)

df = pd.DataFrame(records)

# Export to CSV
df.to_csv(os.path.join(RESULT_DIR, "loc_results.csv"), index=False)

# Stack colors
parts_colors = ["#B15E6C", "#DCB6D5", "#CEC2FF"]
parts_labels = [r'$\text{LoC}_{\text{Setup}}$', r'$\text{LoC}_{\text{Configuration}}$',
                r'$\text{LoC}_{\text{Function Bodies}}$']
x = np.arange(len(use_cases))
width = 0.23  # three bars per group: [-width, 0, +width]

fig, ax = plt.subplots(figsize=(10, 5))

offsets = [-width, 0.0, +width]
for impl, off, hatch in zip(impls, offsets, impl_hatches):
    bottom = np.zeros(len(use_cases))
    for i in range(3):  # stack: provisioning, configuration, business logic
        ax.bar(
            x + off, impl[:, i], width, bottom=bottom,
            color=parts_colors[i], edgecolor='black', linewidth=1.0,
            hatch=hatch
        )
        bottom += impl[:, i]

# Axes & titles
ax.set_ylabel("Lines of Code (LoC)")
# ax.set_title("LoC by Use Case")
ax.set_xticks(x)
ax.set_xticklabels(use_cases, rotation=30, ha="right")

# Legend #1: stack parts (colors)
parts_handles = [Patch(facecolor=parts_colors[i], label=parts_labels[i]) for i in range(3)]
legend1 = ax.legend(handles=parts_handles, title="Code Type",
                    loc="upper left", bbox_to_anchor=(0, 1))
ax.add_artist(legend1)

# Legend #2: implementations (hatches)
impl_handles = [Patch(facecolor="white", edgecolor="black", hatch=h, label=n)
                for h, n in zip(impl_hatches, impl_names)]
legend2 = ax.legend(handles=impl_handles, title="Implementation",
                    loc="upper left", bbox_to_anchor=(0, 0.65))  # slightly lower
ax.add_artist(legend2)

plt.tight_layout()
plt.show()

totA = impl1.sum(axis=1)
totB = impl2.sum(axis=1)
totC = impl3.sum(axis=1)


def minmax_idx_vals(arr):
    i_min = int(np.argmin(arr))
    i_max = int(np.argmax(arr))
    return i_min, int(arr[i_min]), i_max, int(arr[i_max])


a_min_i, a_min_v, a_max_i, a_max_v = minmax_idx_vals(totA)
b_min_i, b_min_v, b_max_i, b_max_v = minmax_idx_vals(totB)
c_min_i, c_min_v, c_max_i, c_max_v = minmax_idx_vals(totC)

# Pairwise absolute differences of totals
pairs = [("A", "B", totA, totB), ("A", "C", totA, totC), ("B", "C", totB, totC)]
best_min = (np.inf, "", "", "")  # (value, p, q, use_case_name)
best_max = (-np.inf, "", "", "")

for p, q, x, y in pairs:
    d = np.abs(x - y)
    i_min = int(np.argmin(d))
    v_min = int(d[i_min])
    i_max = int(np.argmax(d))
    v_max = int(d[i_max])
    if v_min < best_min[0]:
        best_min = (v_min, p, q, use_cases[i_min])
    if v_max > best_max[0]:
        best_max = (v_max, p, q, use_cases[i_max])


# Console output

def percent_change(old, new):
    if old == 0:
        return "N/A"  # avoid division by zero
    change = (new - old) / old * 100
    if change > 0:
        return f"{change:.1f}% increase"
    elif change < 0:
        return f"{-change:.1f}% decrease"
    else:
        return "no change"


print("=== LoC totals per use case ===")
for i, name in enumerate(use_cases):
    A, B, C = int(totA[i]), int(totB[i]), int(totC[i])
    print(
        f"{name}: A={A}  B={B}  C={C}  abs(A-C)={abs(A - C)}, abs(B-C)={abs(B - C)}, %(A-C)={percent_change(A, C)}, %(B-C)={percent_change(B, C)}")

print("\n=== LoC business logic per use case ===")
for i, name in enumerate(use_cases):
    A, B, C = int(impl1[i][2]), int(impl2[i][2]), int(impl3[i][2])
    print(
        f"{name}: A={A}  B={B}  C={C}  abs(A-C)={abs(A - C)}, abs(B-C)={abs(B - C)}, %(A-C)={percent_change(A, C)}, %(B-C)={percent_change(B, C)}")

print("\n=== Min/Max totals (by implementation) ===")
print(f"A: min {a_min_v} ({use_cases[a_min_i]}), max {a_max_v} ({use_cases[a_max_i]})")
print(f"B: min {b_min_v} ({use_cases[b_min_i]}), max {b_max_v} ({use_cases[b_max_i]})")
print(f"C: min {c_min_v} ({use_cases[c_min_i]}), max {c_max_v} ({use_cases[c_max_i]})")

print("\n=== Differences between implementations (total LoC) ===")
print(f"Min difference: {best_min[0]}  between {best_min[1]} and {best_min[2]}  in '{best_min[3]}'")
print(f"Max difference: {best_max[0]}  between {best_max[1]} and {best_max[2]}  in '{best_max[3]}'")
