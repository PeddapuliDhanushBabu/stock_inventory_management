CREATE TABLE stoq_audit (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  actor VARCHAR(255) NOT NULL,
  verb VARCHAR(10) NOT NULL,
  route VARCHAR(500) NOT NULL,
  result_code INT NOT NULL,
  recorded_at TIMESTAMP NOT NULL
);
CREATE TABLE warehouse (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  label VARCHAR(100) NOT NULL UNIQUE
);
CREATE TABLE allocation (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  warehouse_id BIGINT NOT NULL,
  product_id BIGINT NOT NULL,
  units INT NOT NULL,
  UNIQUE (warehouse_id,product_id),
  FOREIGN KEY (warehouse_id) REFERENCES warehouse(id),
  CHECK (units >= 0)
);
CREATE TABLE transfer_log (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  actor VARCHAR(255) NOT NULL,
  sku VARCHAR(255) NOT NULL,
  origin_name VARCHAR(100) NOT NULL,
  target_name VARCHAR(100) NOT NULL,
  units INT NOT NULL,
  moved_at TIMESTAMP NOT NULL
);
