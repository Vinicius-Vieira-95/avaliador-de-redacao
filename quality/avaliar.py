"""Avaliação determinística offline; nenhuma chamada a LLM."""
import argparse
import json
import math
import statistics
from pathlib import Path

def load(path):
    rows = [json.loads(line) for line in Path(path).read_text(encoding="utf-8").splitlines() if line.strip()]
    result = {}
    for row in rows:
        key = row["id"]
        scores = row["notas"]
        if key in result or len(scores) != 5 or any(type(n) is not int or n not in range(0,201,40) for n in scores):
            raise ValueError("ID duplicado ou notas inválidas: " + key)
        result[key] = scores
    if not result:
        raise ValueError("Dataset vazio")
    return result

def metrics(reference, predicted):
    if not reference or reference.keys() != predicted.keys():
        raise ValueError("IDs de referência e previsão devem coincidir")
    errors = [[p-r for r,p in zip(reference[k],predicted[k])] for k in reference]
    totals = [sum(e) for e in errors]
    return {"n":len(errors),"mae_total":statistics.mean(map(abs,totals)),
            "rmse_total":math.sqrt(statistics.mean(e*e for e in totals)),
            "bias_total":statistics.mean(totals),
            "mae_competencias":[statistics.mean(abs(e[i]) for e in errors) for i in range(5)],
            "acerto_exato_competencias":sum(e==0 for row in errors for e in row)/(5*len(errors)),
            "dentro_40_competencias":sum(abs(e)<=40 for row in errors for e in row)/(5*len(errors))}

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("reference")
    parser.add_argument("predictions")
    parser.add_argument("--max-mae",type=float)
    parser.add_argument("--repeat",help="Segunda execução para medir consistência")
    args=parser.parse_args()
    ref,pred=load(args.reference),load(args.predictions)
    result=metrics(ref,pred)
    if args.repeat:
        result["consistencia"]=metrics(pred,load(args.repeat))
    print(json.dumps(result,ensure_ascii=False,indent=2))
    return int(args.max_mae is not None and result["mae_total"]>args.max_mae)

if __name__=="__main__":
    raise SystemExit(main())
