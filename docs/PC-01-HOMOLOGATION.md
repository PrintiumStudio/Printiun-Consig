# PC-01 — Registro de implementação e homologação

Autorização do proprietário: 42 caminhos da revisão 8; repositório público, branch isolada, sem serviços pagos, merge ou instalação física. Base: ce4da2856b0a49d82cd1e23b4e39808b1a31f8f8d6654ffb366a76834c52f3d9.

## Estado inicial da implementação
Fonte Android, 14 entidades Room, DAOs, domínio, operações internas transacionais, UI mínima e 66 cenários escritos (36 JVM, 30 instrumentados). Nenhum resultado de execução ainda confirmado neste relatório. Versões candidatas do escopo e dependências diretas fixadas em catálogo; Gradle wrapper obtido do tag oficial v8.13.0, distribuição e JAR têm checksums oficiais no script/propriedades. CI usa checkout/upload-artifact/emulator-runner com commits de tags verificados.

Três arquivos devem ser gerados pela compilação real: app/gradle.lockfile, gradle/verification-metadata.xml, app/schemas/com.printium.consign.data.ConsignDatabase/1.json. Não foram simulados. Primeira execução de bootstrap coleta candidatos e executa testes; validate/aggregate permanecem falhos enquanto os três arquivos não forem commitados e revisados. Checksums gerados não constituem revisão independente de confiança; comparar fontes e revisar componentes. OSV Maven é verificação de cobertura parcial, não prova de ausência de vulnerabilidades. Revisar compatibilidade efetiva, permissões e diffs.

## Evidências pendentes
G01–G10 todos aguardam resultados reais. Não confundir 66 testes escritos com testes executados. Dispositivo real, acessibilidade prática, versão do aparelho, assinatura release, operação comercial, backup exportável e políticas fiscais permanecem fora da implementação inicial ou pendentes, conforme escopo. PC-07 permanece separado. Sem dados reais, nenhuma instalação física.

## Recuperação
Preservar branch main e docs. Corrigir apenas os caminhos autorizados; revert revisado se regressão. Não apagar banco de usuário. Registrar commit exato, CI run, casos e logs antes de qualquer homologação.

## Diagnóstico inicial e correções
Run 47466393470 (e6bec2e...) falhou antes do Gradle: os quatro jobs de checkout registraram "fatal: mismatched algorithms: client sha1; server sha256"; aggregate falhou corretamente. Correção: checkout Git nativo SHA-256 em repositório público, HEAD exato verificado, sem token persistido; histórico completo para comparar allowlist. Ações restantes mantidas por SHA. Não reduzir checks. Correção de compatibilidade API 26 (não usar BigInteger.longValueExact de API 31), recontagem auditada após mudança de estoque, teste de reconciliação de ledger e semântica de headings. Resultados do novo commit ainda pendentes.

Run 47466556670: checkout SHA-256 e verificação de escopo/wrapper bem-sucedidos; build e instrumentados falharam antes do Gradle por sdkmanager ausente (127); validate falhou corretamente pelos três arquivos gerados pendentes. SHA-256 do JAR conferido independentemente contra publicação Gradle: 81a82aaea5abcc8ff68b3dfcb58b3c3c429378efd98e7433460610fecd7ae45f. Correção usa caminho SDK explícito ou instala ferramentas oficiais Linux 15859902 no runner descartável, checksum publicado 4e4c464f145a7512b57d088ac6c278c03c9eea610886b35a5e0804e74eedf583 (https://developer.android.com/studio/), sem VPS ou serviço pago. Não alterar SDK alvo ou gates.

## Evidência do bootstrap 47466669751
Build, lint e 36 casos unitários distintos aprovados; BUILD SUCCESSFUL, job 145505066524. Arquivos gerados recuperados dos logs, SHA-256 recalculado e comparado com o valor emitido pelo runner: 
- app/gradle.lockfile: fe5cafceb64c971ff79f6fddc50fe5a10f57679ad8f72942f27fdf2662332fe1
- gradle/verification-metadata.xml: 11ffeb3079ef98281a4a5f8299330ff11cf22033774b091d188d947fa36d61e7
- app/schemas/com.printium.consign.data.ConsignDatabase/1.json: 60e6aa4680898aa5c21a3611f4f33f41d94b558388d63df4aa7db73190d14a4f
Schema exportado contém exatamente 14 tabelas previstas; metadata tem 540 componentes, 953 SHA-256, nenhuma regra trusted-artifact; lock gerado pelo Gradle. Incorporados os bytes originais, não simulados. Revisão de vulnerabilidades OSV e recompilação estrita ainda pendentes; os checksums de bootstrap não são autenticação independente de cada dependência.
Emulador API 26: boot confirmado, script encerrado com exit 137 ao iniciar adb shell svc wifi disable, antes dos testes. Causa específica ainda não confirmada; hipótese de pressão de recursos. API 36 ainda não confirmada. Nenhuma homologação física ou total.

API 36 também falhou antes dos testes: SecurityException ao emitir broadcast protegido AIRPLANE_MODE a partir do UID shell. Ajuste: usar cmd connectivity airplane-mode enable; fallback restrito ao emulador legado Google APIs com root verificado, nunca no telefone do usuário; desativar Wi-Fi e dados, confirmar configurações e ausência de rede padrão ativa antes de testar. Stop Gradle e limitar recursos do AVD, hipótese de mitigação do exit 137 API 26 (causa não confirmada). Gate offline continua obrigatório e falha se evidência insuficiente. 

## Diagnóstico 47467261545 — bloqueio de segurança e reprodutibilidade
Todos os jobs falharam; os 42 caminhos existem e wrapper/source passaram. API26: verificação do POM org.jetbrains.kotlin.android:org.jetbrains.kotlin.android.gradle.plugin:2.2.21 rejeitada no Gradle Plugin Portal. Build/API36: kotlin-stdlib-common:2.2.21 consta no lock mas não foi resolvido em debugRuntimeClasspath. Validate: OSV retornou 57 IDs de advisories (confirmar associação por coordenada; não implica 57 vulnerabilidades no APK). Não desabilitar verificação, não aceitar hashes divergentes nem remover entradas do lock por tentativa. Adicionado diagnóstico por coordenada OSV, comparação de POM nos dois repositórios oficiais e relatório dependencyInsight/verification. Versões não alteradas; possíveis atualizações ou mudanças de dependência exigem proposta e aprovação conforme seção 2 do escopo. Gates permanecem estritos; execução diagnóstica pode falhar novamente. Sem instalação física ou merge.
