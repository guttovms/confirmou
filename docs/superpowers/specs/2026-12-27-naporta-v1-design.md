# Pode Enviar v1: desenho

Data: 2026-12-27. Desenho geral aprovado; este documento detalha as decisões e foi atualizado a cada etapa. O nome era Na Porta e mudou na etapa 4, porque existe uma empresa brasileira de entregas chamada naPorta.

## 1. Objetivo

Evitar que uma loja despache um pedido com pagamento na entrega que o cliente não quer mais. O sistema pede a confirmação do cliente, só libera o envio depois dela e mostra quanto frete foi perdido e evitado.

**A dor:** nesse tipo de venda o cliente não pagou nada, então recusar o pacote não custa nada a ele, e a loja paga o frete de ida e de volta. Uma empresa de logística da Índia relata cerca de 26% de devolução nesses pedidos, contra menos de 2% nos pagos antes ([citado aqui](https://monochat.ai/blog/cod-order-confirmation-whatsapp)). Um guia do setor fala em 15% a 30% na América Latina ([fonte](https://fufills.com/en/cash-on-delivery-latin-america-guide)). Os dois números vêm de empresas que vendem solução para o problema, e a segunda publica valores diferentes em outras páginas, então o README não cita nenhum. Não encontramos um dado do Brasil.

**Público:** loja brasileira que vende com pagamento na entrega e hoje confirma os pedidos um a um, por mensagem ou ligação. As telas são em português.

**Pronto quando:**

1. um pedido percorre o caminho da chegada à entrega, com a confirmação feita pela página do cliente;
2. nenhum pedido sem confirmação é liberado, nem com pedidos simultâneos;
3. os testes provocam as falhas da seção 8 em um PostgreSQL real e passam no CI;
4. o projeto roda em outra máquina seguindo só o README.

## 2. Fora desta versão

WhatsApp, SMS e e-mail reais, integração com Shopify e outras plataformas, várias lojas, cobrança, previsão de risco com IA, consulta de CEP, emissão de etiqueta, cálculo de frete, horário de silêncio para mensagens e hospedagem.

Sem um canal real, esta versão é uma demonstração: nenhuma loja consegue usá-la com clientes de verdade. O canal fica atrás de uma interface para que o WhatsApp entre depois sem mudar as regras.

## 3. Tecnologia

- Java 25 e Spring Boot 4.2, em uma só aplicação, com Maven.
- PostgreSQL, com migrações em Flyway e acesso por Spring Data JPA.
- Telas em Thymeleaf, geradas no servidor.
- Testes com JUnit e Testcontainers. GitHub Actions no CI.
- Custo: zero para desenvolver, testar e demonstrar.

| Decisão | Alternativa descartada | Motivo |
|---|---|---|
| Uma aplicação | Microsserviços | Um domínio pequeno e uma pessoa desenvolvendo |
| Fila em tabela do banco | Kafka ou RabbitMQ | A mensagem precisa ser gravada na mesma transação do pedido |
| Telas no servidor | React | São poucas telas, e o foco do projeto é o back-end |
| PostgreSQL nos testes | Banco em memória | As travas testadas são do PostgreSQL |

## 4. Partes do sistema

| Parte | Responsabilidade | Depende de |
|---|---|---|
| `order` | Situações do pedido, regras de mudança e histórico | Banco |
| `confirmation` | Link e página do cliente | `order` |
| `message` | Fila de mensagens, novas tentativas e canal de envio | `order`, banco e canal |
| `deadline` | Lembrete e fim do prazo | `order` e `message` |
| `api` | Rotas usadas pela loja | `order` |
| `panel` | Listas, decisões da loja e números | `order` e `message` |
| `demo` | Celular simulado e pedidos fictícios, só no perfil `demo` | Todas |

A tabela de mudanças permitidas é Java puro, sem Spring nem banco, e é testada sozinha. Toda mudança de situação passa por um único serviço em `order`.

A hora vem sempre de um relógio injetado. Assim os testes e a demonstração avançam o tempo sem esperar.

## 5. Dados

- **Pedido:** número da loja (único), primeiro nome e telefone do cliente, itens, valor total, frete de ida, frete de volta, endereço, resumo do conteúdo original, situação, código do link e datas.
- **Mensagem:** pedido, tipo (`confirmacao` ou `lembrete`), texto, situação (`pendente`, `enviada`, `falhou`, `descartada`), tentativas e hora da próxima tentativa.
- **Histórico:** pedido, situação anterior e nova, quem mudou (`cliente`, `loja` ou `relogio`), detalhe e data. Só recebe linhas novas.

Valores em centavos de real, como número inteiro. Datas em UTC no banco e no horário de Brasília nas telas.

## 6. Situações do pedido

```
aguardando ──► confirmado ──► liberado ──► entregue
    │              │                  └──► devolvido
    ├──────────────┴──► cancelado
    │                       ▲
    └──► sem_resposta ──────┤
                └──► confirmado
```

| De | Para | Quem muda | Quando |
|---|---|---|---|
| `aguardando` | `confirmado` | cliente ou loja | Confirma na página, ou a loja confirmou por telefone |
| `aguardando` | `cancelado` | cliente ou loja | Desiste ou a loja cancela |
| `aguardando` | `sem_resposta` | relógio | Prazo vencido ou mensagem não entregue |
| `sem_resposta` | `confirmado` | cliente ou loja | Resposta atrasada, ou a loja confirmou por telefone |
| `sem_resposta` | `cancelado` | cliente ou loja | Desiste ou a loja cancela |
| `confirmado` | `cancelado` | cliente ou loja | Só antes da liberação |
| `confirmado` | `liberado` | loja | Pede a liberação antes de emitir a etiqueta |
| `liberado` | `entregue` | loja | Informa o resultado |
| `liberado` | `devolvido` | loja | Informa o motivo: `recusa`, `ausencia` ou `endereco` |

Qualquer outra mudança é negada. `entregue`, `devolvido` e `cancelado` são finais.

`devolvido` tem motivo porque cliente ausente e endereço errado também voltam para a loja, mas não são recusa. Misturar os três distorceria a taxa.

**Endereço.** O cliente pode corrigir rua, número, complemento, bairro e CEP até a liberação. Cidade e estado são fixos, porque o frete foi calculado para eles. A liberação devolve o endereço final, e é esse que vai na etiqueta.

## 7. Fluxo

1. **Entrada.** A loja envia o pedido. O sistema grava o pedido, o histórico e a mensagem de confirmação em uma só transação.
2. **Envio.** Uma tarefa busca as mensagens pendentes e entrega ao canal. Se falhar, tenta de novo com intervalo crescente, até 5 vezes. Mensagem de pedido que já foi respondido é descartada.
3. **Resposta.** O cliente abre o link e confirma, corrige o endereço ou cancela.
4. **Lembrete.** Sem resposta 4 horas depois do envio, vai um único lembrete.
5. **Fim do prazo.** Sem resposta 24 horas depois do envio, o pedido vai para `sem_resposta` e aparece na lista da loja. Ele não é cancelado sozinho, para não perder venda boa.
6. **Liberação.** A loja pede a liberação. Só um pedido `confirmado` passa.
7. **Resultado.** A loja informa entrega ou devolução.

Os prazos contam a partir do envio, não da chegada do pedido, porque antes disso o cliente não sabia de nada. Se a mensagem de confirmação falhar de vez, o pedido vai direto para `sem_resposta`, com esse motivo visível. Se só o lembrete falhar, o prazo segue normalmente.

Os valores de 4 horas, 24 horas e 5 tentativas são palpites iniciais, sem dado que os sustente. Os três ficam na configuração.

### Rotas da loja

| Rota | Resposta |
|---|---|
| `POST /api/orders` | 201 se é novo; 200 se é repetido e igual; 409 se o número existe com outro conteúdo. A comparação usa o conteúdo original, então uma correção de endereço feita pelo cliente não gera conflito |
| `GET /api/orders/{numero}` | Situação e histórico |
| `POST /api/orders/{numero}/release` | 200 com o endereço final; 409 com a situação atual se não puder liberar |
| `POST /api/orders/{numero}/decision` | Confirma ou cancela em nome da loja, com motivo |
| `POST /api/orders/{numero}/result` | Registra `entregue` ou `devolvido` |

Repetir uma liberação ou um resultado igual devolve a mesma resposta, sem nova linha no histórico.

### Página do cliente

Mostra a loja, o primeiro nome, os itens, o valor e o endereço. Depois da liberação ou do cancelamento vira só leitura e deixa de mostrar o endereço.

Cancelar pede uma segunda tela, porque não tem volta e um toque errado no celular é comum.

Abrir o link nunca muda o pedido. Aplicativos de mensagem abrem links sozinhos para mostrar a prévia, e isso não pode confirmar uma compra. A mudança só acontece pelo botão.

### Painel

- Pedidos por situação, com a lista `sem_resposta` primeiro.
- Pedido aberto, com o histórico e as mensagens enviadas. A loja confirma ou cancela por ali, com motivo. Liberar e informar o resultado continuam pela API.
- **Taxa de recusa:** devolvidos por recusa ÷ (entregues + devolvidos).
- **Taxa de devolução:** todos os devolvidos ÷ (entregues + devolvidos).
- **Frete perdido:** ida e volta dos devolvidos.
- **Frete evitado (estimado):** ida e volta dos pedidos que o cliente cancelou antes da liberação. É uma estimativa para cima, porque parte desses clientes poderia ter aceitado o pacote. Cancelamento feito pela loja não entra.

O visual foi escolhido em 27/12/2026, a partir de esboços: barra lateral, painéis arredondados, fonte Onest, aparência clara e escura. Em 28/12/2026 as cores passaram a ser as do Contesta: preto, branco e cinzas. O que pede atenção aparece invertido, com fundo preto na aparência clara e branco na escura.

## 8. Falhas previstas

| Falha | O que acontece |
|---|---|
| A loja envia o mesmo pedido duas vezes, até ao mesmo tempo | O número é único no banco. Existe um pedido e uma mensagem |
| O cliente cancela enquanto a loja libera | A linha do pedido fica travada durante a mudança. Vale quem chegou primeiro, e o outro recebe a situação real |
| O cliente corrige o endereço enquanto a loja libera | Mesma trava. Ou a correção entra na etiqueta, ou o cliente é avisado de que o pedido já saiu |
| O cliente responde no instante em que o prazo vence | Mesma trava. Se o prazo vencer antes, a resposta ainda é aceita a partir de `sem_resposta` |
| A loja decide com uma página aberta antes de o cliente responder | A página envia a situação que a loja viu. Se alguém respondeu depois disso, a decisão é recusada e a loja vê a situação atual. O fim do prazo não conta como resposta |
| O sistema cai depois de gravar o pedido | A mensagem está gravada e sai quando ele voltar |
| O sistema cai depois de enviar e antes de anotar o envio | O cliente pode receber a mensagem duas vezes. O link é o mesmo, então não há efeito no pedido |
| O canal está fora do ar | Novas tentativas e, no limite, `sem_resposta` |

A fila garante que a mensagem não se perde. Ela não garante envio único, e o README dirá isso.

## 9. Segurança e privacidade

- **Rotas da loja:** uma chave de acesso no cabeçalho, definida no `.env`.
- **Painel:** um usuário e uma senha, definidos no `.env`, com proteção contra envio de formulário por outro site.
- **Link do cliente:** código aleatório de 256 bits, inviável de adivinhar. A página pede para não ser indexada nem informar seu endereço a outros sites.
- **Registros do sistema:** número do pedido e situação. Nunca nome, telefone, endereço ou código do link.
- **Dados:** só pessoas, telefones e endereços fictícios no repositório.
- Uma rota que não esteja na lista de permitidas é negada.
- A aplicação não inicia sem a chave e a senha configuradas.

## 10. Testes

1. **Regras:** toda combinação de situação e mudança, permitida ou negada, sem banco.
2. **Concorrência, em PostgreSQL real:** pedido duplicado, cancelamento contra liberação e correção de endereço contra liberação. Cada disputa é repetida 100 vezes, conferindo situação final, resposta aos dois lados e histórico.
3. **Queda:** a mensagem sobrevive a uma falha entre gravar e enviar.
4. **Prazos:** lembrete, fim do prazo e falha definitiva da mensagem, avançando o relógio.
5. **Rotas e páginas:** respostas da seção 7, acesso sem chave negado e abertura do link sem efeito.
6. **Números do painel:** conjunto pequeno de pedidos com resultado calculado à mão.

## 11. Demonstração

O perfil `demo` cria 1.000 pedidos fictícios, sempre os mesmos, e avança o relógio para gerar um histórico de 30 dias. O histórico passa pelo mesmo serviço, pela mesma fila e pelos mesmos prazos do sistema real, sem gravar nada direto no banco.

Uma tela de "celular do cliente" mostra as mensagens e abre o link real. Ela também faz um pedido novo e avança o relógio 4 horas ou 1 dia.

A tela mostra mensagens sem pedir senha, então existem três proteções: a rota só existe no perfil `demo`, o programa só atende o próprio computador, e o perfil se recusa a usar um banco que já tenha pedidos. O banco da demonstração é separado, fica na memória e é recriado a cada início.

O comportamento dos clientes simulados é inventado, e as proporções ficarão no README. A demonstração prova que o sistema funciona. **Ela não prova que a confirmação reduz recusas**, e nenhum percentual de redução será publicado.

## 12. Etapas

1. **Regras e rotas:** projeto, banco, situações, rotas da loja, testes de regra e de concorrência, CI.
2. **Mensagens e prazos:** fila, novas tentativas, canal simulado, lembrete e fim do prazo.
3. **Telas:** referências visuais, página do cliente e painel.
4. **Publicação:** demonstração, README em inglês com imagens e revisão antes de tornar público.

Cada etapa termina com os testes passando e pode ser mostrada sozinha.

## 13. Antes de começar

- Instalar o Java 25 e um programa que rode contêineres, exigido pelo Testcontainers.
