# Confirmou

Confirmou ("confirmed" in Portuguese) is for online stores that take payment on delivery. Before a parcel leaves, it asks the customer to confirm the order. Only a confirmed order can be released for shipping.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/phone-dark.png">
  <img src="docs/images/phone-light.png" alt="The demo: buttons to place an order and move the clock, next to a phone with the confirmation message and the reminder">
</picture>

*The demo lets you play the customer. The screens are in Portuguese because they are made for Brazilian stores, and all the data is fictional.*

**Watch the tour:** [English](https://guttovms.github.io/confirmou/video/confirmou-demo-en.mp4) · [Português](https://guttovms.github.io/confirmou/video/confirmou-demo-pt.mp4)

*Made from screenshots of the demo, with fictional data. The voice is the author's, cloned with [ElevenLabs](https://elevenlabs.io).*

## Why

With payment on delivery, the customer has not paid anything yet, so refusing the parcel costs them nothing. The store pays the freight both ways. The manual fix is to message or call every customer before shipping.

How often it happens is hard to pin down. The numbers I found come from companies that sell services for this market, and they do not agree with each other. I found no independent number for Brazil.

## How it works

| Step | What happens |
|---|---|
| The store sends an order | The order and its confirmation message are saved in one transaction |
| The customer opens the link | They confirm, fix the address or cancel. No login, no app |
| Nobody answers | One reminder after 4 hours. After 24 hours the order goes to a list for the store to call. It is never cancelled by itself |
| The store asks to ship | Only a confirmed order is released, with the final address for the label |
| The store records the result | The panel shows how much freight was lost, and how much was avoided |

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/panel-dark.png">
  <img src="docs/images/panel-light.png" alt="The store panel: refusal rate, return rate, lost and avoided freight, and the orders that nobody answered">
</picture>

*The panel opens on the orders that need a person.*

<img src="docs/images/customer.png" width="300" alt="The customer page on a phone: items, amount to pay, address, and a button to confirm">

*The page behind the link. Opening it never changes the order, because messaging apps open links on their own to show a preview.*

## When two things happen at once

This is where most of the work went. The tests start both actions of each row at the same moment, 100 times, on a real PostgreSQL:

| At the same time | What must be true |
|---|---|
| The store sends the same order twice | One order and one message |
| The customer cancels and the store ships | Only one wins, and the other is told what happened |
| The customer fixes the address and the store ships | The label never has an address that was already replaced |
| The customer answers as the deadline ends | The answer is kept |
| The customer answers as the last attempt to send the message fails | The answer is kept |
| Two message senders run together | The message goes out once |
| Two deadline jobs run together | One reminder |
| Someone reads the order while it changes | The status always matches the history |

A message that was not sent yet survives if the program stops. After 5 failed attempts, the order goes to the store's list instead. What the queue does not promise is to send only once: if the program stops between sending a message and writing that down, the customer gets it again. The link is the same, so the order does not change.

## Try it

You need Java 25 and Docker running.

```bash
git clone https://github.com/guttovms/confirmou.git
cd confirmou
./mvnw spring-boot:run -Dspring-boot.run.profiles=demo
```

Open http://localhost:8080/demo. The demo has its own temporary database, only answers on your computer, and deletes everything when it stops.

1. Click **Fazer um pedido** to place an order, then open the link on the phone and answer as the customer.
2. Place another order and do not answer. **Avançar 4 horas** moves the clock 4 hours and brings the reminder. **Avançar 1 dia** ends the deadline.
3. Open the store panel with user `loja` and password `demonstracao`.
4. Ask to ship the first order. Before the customer confirms, the answer is 409. After that, it is 200 with the address:

```bash
curl -X POST http://localhost:8080/api/orders/2001/release \
  -H 'X-Api-Key: demo-key-only-for-this-computer-000'
```

### Where the demo numbers come from

The demo starts with 1,000 orders over 30 days. They are not rows copied into the database: a simulated customer and a simulated store use the same code as real ones, with the clock moved to the past. The draw has a fixed seed, so everyone sees the same totals.

I made up how people behave:

| Behavior | Share |
|---|---|
| Answer within 4 hours, after the reminder, or never | 70%, 10%, 20% |
| Cancel, among those who answer | 12% |
| Confirm by phone, among those who never answered | 60% |
| Delivered, refused, nobody home, wrong address | 91%, 5%, 3%, 1% |

So the demo shows that the system works. **It does not show that asking for confirmation reduces refusals.** That needs a real store.

## Use the API

To run it without the demo, copy `.env.example` to `.env`, fill in the key and the password, and start it with `./mvnw spring-boot:run`. Every call needs the `X-Api-Key` header.

| Call | Answer |
|---|---|
| `POST /api/orders` | 201 for a new order, 200 for the same order again, 409 if the number exists with other content |
| `GET /api/orders/{number}` | Status and history |
| `POST /api/orders/{number}/release` | 200 with the final address, or 409 with the current status |
| `POST /api/orders/{number}/decision` | Confirms or cancels for the store, with a reason |
| `POST /api/orders/{number}/result` | Records that it was delivered or returned |

## Privacy

- The customer link has a random 256-bit code. The page asks not to be indexed and does not tell other sites its address.
- After the order ships or is cancelled, the page stops showing the address.
- Logs have the order number, never the name, phone, address or link.
- A route that nobody allowed is denied.

## Limits

- **Messages are simulated.** There is no WhatsApp, SMS or email yet, so a store cannot use it with real customers.
- There is one store and one panel user, and nothing limits password attempts. Do not put it on the internet with real data.
- The panel does not refresh by itself.
- The 4 hours, the 24 hours and the 5 attempts to send a message are first guesses. You can change them in `application.properties`.
- Avoided freight is a high estimate: some customers who cancelled might have accepted the parcel.

## Code

Java 25, Spring Boot 4.2, PostgreSQL 18, Flyway, Thymeleaf, JUnit and Testcontainers.

| Package | Contents |
|---|---|
| `order` | Statuses, allowed changes and history. Every change goes through one service |
| `message` | Message queue, new attempts and the channel |
| `deadline` | Reminder and end of the deadline |
| `confirmation` | Customer page |
| `panel` | Store panel |
| `api` | Routes for the store |
| `demo` | Simulated month and phone, only in the `demo` profile |

The design and the plans are in `docs/superpowers`, in Portuguese. To run the tests, with Docker running:

```bash
./mvnw verify
```

## License

[MIT](LICENSE). The Onest font has [its own license](src/main/resources/static/assets/onest-LICENSE.txt).
