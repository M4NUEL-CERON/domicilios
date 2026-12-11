import 'reflect-metadata';
import { NestFactory } from '@nestjs/core';
import { AppModule } from './app.module.js';

const app = await NestFactory.create(AppModule);
app.enableShutdownHooks(); // on SIGTERM the Kafka consumer leaves its group cleanly
await app.listen(Number(process.env.PORT ?? 3000));
