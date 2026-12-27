#!/usr/bin/env python3
"""
Selective Q8_0 quantizer for ACE-Music-V1-Flash dit.gguf.

Converts ONLY large 2D projection matrices (mlp/attn/gdn weights whose
innermost dimension is divisible by 32 and element count >= 65536) to Q8_0,
keeping embeddings, norms, biases, and small projections exact (F16/F32).

Typical result: DiT file ~5.6 GB -> ~3.5 GB, loaded weights ~4.68 GB -> ~2.55 GB.
"""

import argparse
from pathlib import Path
import numpy as np
import gguf

PROJ_KEYWORDS = (".mlp.gate", ".mlp.up", ".mlp.down", ".attn.q", ".attn.k", ".attn.v", ".attn.o", ".gdn.qkv", ".gdn.z", ".gdn.a", ".gdn.b", ".gdn.out")
KEEP_KEYWORDS = ("embed", "norm", "bias", "t_embed", "flow_head", "proj_in", "target_proj", "src_proj", "prompt_proj", "lyric_proj")


def should_quantize(name: str, arr: np.ndarray) -> bool:
    if arr.ndim != 2:
        return False
    if any(k in name for k in KEEP_KEYWORDS):
        return False
    if not any(k in name for k in PROJ_KEYWORDS):
        return False
    if arr.shape[-1] % 32 != 0:
        return False
    if arr.size < 65536:
        return False
    return True


def quantize_dit(src: Path, dst: Path) -> None:
    reader = gguf.GGUFReader(str(src))
    arch_field = reader.get_field("general.architecture")
    arch = str(bytes(arch_field.parts[-1]), "utf-8") if arch_field else "ace-music-flash-dit"

    writer = gguf.GGUFWriter(str(dst), arch)

    # Copy KV metadata verbatim
    for field in reader.fields.values():
        if field.name in ("GGUF.version", "GGUF.tensor_count", "GGUF.kv_count", "general.architecture"):
            continue
        t = field.types[0]
        if t == gguf.GGUFValueType.STRING:
            writer.add_string(field.name, str(bytes(field.parts[-1]), "utf-8"))
        elif t == gguf.GGUFValueType.UINT32:
            writer.add_uint32(field.name, int(field.parts[-1][0]))
        elif t == gguf.GGUFValueType.INT32:
            writer.add_int32(field.name, int(field.parts[-1][0]))
        elif t == gguf.GGUFValueType.FLOAT32:
            writer.add_float32(field.name, float(field.parts[-1][0]))
        elif t == gguf.GGUFValueType.BOOL:
            writer.add_bool(field.name, bool(field.parts[-1][0]))

    q_count = 0
    keep_count = 0
    q_bytes_before = 0
    q_bytes_after = 0

    for tensor in reader.tensors:
        arr = np.array(tensor.data)
        if tensor.tensor_type in (gguf.GGMLQuantizationType.F16, gguf.GGMLQuantizationType.BF16, gguf.GGMLQuantizationType.F32):
            if should_quantize(tensor.name, arr):
                f32 = arr.astype(np.float32)
                q_arr = gguf.quants.quantize(f32, gguf.GGMLQuantizationType.Q8_0)
                writer.add_tensor(tensor.name, q_arr, raw_dtype=gguf.GGMLQuantizationType.Q8_0)
                q_count += 1
                q_bytes_before += arr.nbytes
                q_bytes_after += q_arr.nbytes
                continue
        writer.add_tensor(tensor.name, arr, raw_dtype=tensor.tensor_type)
        keep_count += 1

    writer.write_header_to_file()
    writer.write_kv_data_to_file()
    writer.write_tensors_to_file()
    writer.close()

    print(
        f"Selective Q8_0 complete: {q_count} matrices quantized "
        f"({q_bytes_before / 1e9:.2f} GB -> {q_bytes_after / 1e9:.2f} GB), "
        f"{keep_count} tensors kept exact."
    )


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("src", type=Path)
    parser.add_argument("dst", type=Path)
    args = parser.parse_args()
    quantize_dit(args.src, args.dst)


if __name__ == "__main__":
    main()
