# PRINTIUM Engineering Excellence Standard v1.0

Referências educacionais, não certificação ou afiliação institucional:
- [MIT 6.005 Software Construction](https://ocw.mit.edu/courses/6-005-software-construction-spring-2016/pages/syllabus/): especificações, invariantes, abstração, testes, prevenção de condições de corrida e manutenibilidade. Aplicação: funções financeiras puras, contratos de domínio, transações atômicas, limites e testes antes de correções.
- [Harvard CS50](https://cs50.harvard.edu/x/2025/courses/): algoritmos, encapsulamento, estruturas de dados, recursos, segurança. Aplicação: estruturas simples, validação de entrada, código legível, depuração baseada em evidência e minimização de dependências.
- [Yale UX Field Guide](https://usability.yale.edu/ux/ux-field-guide): descoberta, planejamento, construção e validação de experiência. Aplicação: fluxo de acerto curto, linguagem familiar, prototipagem, acessibilidade e teste com proprietário.
- [Android Architecture](https://developer.android.com/topic/architecture/recommendations) e [Offline-first](https://developer.android.com/topic/architecture/data-layer/offline-first): separação UI/dados, fluxo unidirecional, fonte local de verdade, testes e recuperação.

## Padrão do projeto
Preferir menor solução que satisfaça requisitos. Uma aplicação modular por pacotes, sem infraestrutura desnecessária. Revisão de código por diffs, dependências fixadas e justificadas, wrapper verificado, permissões mínimas. Testar contratos e limites em vez de apenas cobertura numérica; cenários de erro e regressões são obrigatórios. Não usar dados reais em fixtures. Testar TalkBack, fonte ampliada, contraste, alvos de toque, teclado, feedback e erros de leitura. Medir fluxo real sem confundir meta com evidência.

## Entrega
Cada etapa: requisitos e exclusões; arquivos; riscos; testes; evidência por commit; checklist de mudanças; pendências; rollback. Sem merge, release, serviços pagos ou alterações de escopo sem aprovação. Gate 10/10 significa todos os critérios satisfeitos com prova, não ausência absoluta de defeitos.
