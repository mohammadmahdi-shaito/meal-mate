import pytest
from app.tools import Plan


def test_plan_shape():
    request = '{"start":"2027-01-01","end":"2027-01-07","slots":["dinner"],"servings":2,"requested":[1,5,6],"filters":{}}'
    assert Plan.model_validate_json(request).requested == [1, 5, 6]
    with pytest.raises(ValueError):
        Plan.model_validate_json(request.replace("dinner","brunch"))
