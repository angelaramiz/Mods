package com.angel.erosionflow.temperatura;

/**
 * Implementada por BlockEntities que son máquinas térmicas y exponen su
 * temperatura máxima admisible y su temperatura objetivo actual (H3-F2,
 * mostradas también en Jade).
 */
public interface MaquinaTermica {
    double temperaturaMaximaC();

    double temperaturaObjetivoC();
}
