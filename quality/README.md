# Avaliação de qualidade sem LLM juiz

Execute com Python 3, sem dependências externas:

    python -m unittest discover -s quality -p "test_*.py"
    python quality/avaliar.py quality/exemplos/referencia.jsonl quality/exemplos/previsao.jsonl --max-mae 100

Os exemplos são sintéticos, exclusivamente para testar o cálculo. Não são notas humanas nem evidência de precisão ENEM. Para calibração real, obtenha redações autorizadas, anonimizadas, com tema, notas por competência e revisão humana independente. Separe calibração e validação por redação; mantenha versões de prompt, modelo e dataset. Exporte previsões no formato JSONL id/notas, sem dados pessoais. Use --repeat para comparar duas execuções do mesmo conjunto. MAE total pode esconder compensação entre competências; analise também MAE por competência, viés, RMSE e concordância. O limite de 100 é apenas exemplo, não critério oficial. Não altere o prompt para melhorar resultados sintéticos. Logs ai_quality registram latência e sucesso; ai_usage registra consumo e custo estimado. Não há chamadas pagas automáticas nem avaliação humana disponível neste PR.
