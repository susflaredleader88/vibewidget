import json

def exec_user_code(code_str):
    ns = {}
    try:
        exec(code_str, ns)
        if "render" in ns and callable(ns["render"]):
            res = ns["render"]()
            return json.dumps(res)
        return json.dumps({"title": "Ошибка", "body": "Нужна функция render()"})
    except Exception as e:
        return json.dumps({"title": "Ошибка Python", "body": str(e)})