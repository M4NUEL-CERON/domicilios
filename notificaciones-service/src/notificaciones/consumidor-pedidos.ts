import { Injectable, Logger, OnApplicationBootstrap, OnApplicationShutdown } from '@nestjs/common';
import { KafkaJS } from '@confluentinc/kafka-javascript';
import { leerEvento } from './evento-pedido.js';
import { NotificacionesService } from './notificaciones.service.js';

export const TOPIC_PEDIDOS = 'pedidos.eventos';

/** Kafka input adapter: reads order events and hands them to the service. */
@Injectable()
export class ConsumidorPedidos implements OnApplicationBootstrap, OnApplicationShutdown {
  private readonly logger = new Logger(ConsumidorPedidos.name);
  private consumer?: KafkaJS.Consumer;

  constructor(private readonly notificaciones: NotificacionesService) {}

  async onApplicationBootstrap() {
    const kafka = new KafkaJS.Kafka({
      kafkaJS: {
        clientId: 'notificaciones-service',
        brokers: (process.env.KAFKA_BROKERS ?? 'localhost:9092').split(','),
      },
    });
    // one group: each partition is read by a single instance of this service; a new group starts from the beginning
    this.consumer = kafka.consumer({
      kafkaJS: { groupId: 'notificaciones-service', fromBeginning: true },
      // librdkafka re-reads cluster metadata every 5 min by default: a topic created after we subscribed would wait that long
      'topic.metadata.refresh.interval.ms': 10_000,
    });
    await this.consumer.connect();
    await this.consumer.subscribe({ topics: [TOPIC_PEDIDOS] });
    // the offset only moves on after eachMessage resolves; if it throws (Mongo down) the message is read again
    await this.consumer.run({ eachMessage: async ({ message }) => this.procesar(message.value) });
    this.logger.log(`Escuchando ${TOPIC_PEDIDOS}`);
  }

  async onApplicationShutdown() {
    await this.consumer?.disconnect();
  }

  async procesar(valor: Buffer | null | undefined): Promise<void> {
    const evento = leerEvento(valor);
    if (!evento) {
      // shortcut: a malformed message is logged and skipped so it cannot block its partition; a dead-letter topic would keep it
      this.logger.warn('Mensaje ignorado: no es un evento de pedido válido');
      return;
    }
    const nuevas = await this.notificaciones.registrar(evento);
    this.logger.log(`${evento.tipo} ${evento.pedidoId}: ${nuevas} notificaciones nuevas`);
  }
}
