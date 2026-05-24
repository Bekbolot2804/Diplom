"""Свойства входных векторов (Hypothesis) для устойчивости API."""
import json
import math

from hypothesis import given, settings
from hypothesis import strategies as st

from train import load_or_generate


def test_synthetic_dataset_loads():
    df = load_or_generate(None)
    assert "Class" in df.columns
    assert len(df) > 1000


@given(
    st.lists(
        st.floats(allow_nan=False, allow_infinity=False, width=32, min_value=-1e3, max_value=1e3),
        min_size=30,
        max_size=30,
    )
)
@settings(max_examples=30)
def test_feature_vector_json_roundtrip(features):
    s = json.dumps(features)
    back = json.loads(s)
    assert len(back) == 30
    assert all(isinstance(x, (int, float)) and not math.isnan(float(x)) for x in back)
